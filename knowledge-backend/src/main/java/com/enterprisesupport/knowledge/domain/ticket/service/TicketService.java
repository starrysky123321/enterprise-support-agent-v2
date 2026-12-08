package com.enterprisesupport.knowledge.domain.ticket.service;

import com.enterprisesupport.knowledge.domain.ticket.model.TicketPriority;

import com.enterprisesupport.knowledge.domain.ticket.model.RagSuggestionStatus;

import com.enterprisesupport.knowledge.domain.ticket.model.TicketStatus;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.enterprisesupport.knowledge.infrastructure.cache.MultiLevelCacheService;
import com.enterprisesupport.knowledge.infrastructure.web.BusinessException;
import com.enterprisesupport.knowledge.infrastructure.web.ErrorCode;
import com.enterprisesupport.knowledge.domain.ticket.model.SupportTicketEntity;
import com.enterprisesupport.knowledge.domain.ticket.model.TicketCommentEntity;
import com.enterprisesupport.knowledge.domain.ticket.model.TicketTransitionEntity;
import com.enterprisesupport.knowledge.infrastructure.lock.RedisDistributedLock;
import com.enterprisesupport.knowledge.domain.ticket.port.SupportTicketMapper;
import com.enterprisesupport.knowledge.domain.ticket.port.TicketCommentMapper;
import com.enterprisesupport.knowledge.domain.ticket.port.TicketTransitionMapper;
import com.enterprisesupport.knowledge.rag.port.RagGateway;
import com.enterprisesupport.knowledge.rag.port.RagSuggestionResult;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.UUID;
import java.util.concurrent.Executor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.*;
@Service
public class TicketService {
    private final SupportTicketMapper tickets; private final TicketCommentMapper comments; private final TicketTransitionMapper transitions;
    private final RagGateway rag; private final RedisDistributedLock lock; private final MultiLevelCacheService cache;
    private final Executor executor; private final TransactionTemplate transactions;
    public TicketService(SupportTicketMapper tickets, TicketCommentMapper comments, TicketTransitionMapper transitions, RagGateway rag, RedisDistributedLock lock, MultiLevelCacheService cache, @Qualifier("ragAsyncExecutor") Executor executor, PlatformTransactionManager manager) {
        this.tickets=tickets; this.comments=comments; this.transitions=transitions; this.rag=rag; this.lock=lock; this.cache=cache; this.executor=executor; this.transactions=new TransactionTemplate(manager); this.transactions.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }
    @Transactional
    public SupportTicketEntity createTicket(String workspaceId, String title, String description, TicketPriority priority, UUID reporterId, String operatorName, String traceId) {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC); var t = new SupportTicketEntity();
        t.setTicketNo("TK-" + now.format(DateTimeFormatter.BASIC_ISO_DATE) + "-" + UUID.randomUUID().toString().replace("-", ""));
        t.setWorkspaceId(workspaceId); t.setTitle(title); t.setDescription(description); t.setPriority(priority); t.setStatus(TicketStatus.OPEN); t.setReporterAccountId(reporterId); t.setRagStatus(RagSuggestionStatus.PENDING); t.setSlaDueAt(now.plusHours(priority.slaHours())); t.setSlaBreached(false); t.setVersion(0); t.setCreatedAt(now); t.setUpdatedAt(now);
        tickets.insert(t); recordTransition(t.getId(), null, TicketStatus.OPEN, reporterId, operatorName, null);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() { @Override public void afterCommit() { try { executor.execute(() -> refreshRag(t.getId(), traceId)); } catch (RuntimeException rejected) { markDegraded(t.getId()); } } });
        return t;
    }
    public SupportTicketEntity getTicketDetail(Long id) {
        SupportTicketEntity t = cache.getOrLoad("ticket", id.toString(), SupportTicketEntity.class, Duration.ofMinutes(5), () -> tickets.selectById(id));
        if (t == null) throw new BusinessException(ErrorCode.NOT_FOUND); return t;
    }
    public Page<SupportTicketEntity> listTickets(String workspaceId, TicketStatus status, UUID assigneeId, long page, long size) {
        var query = new LambdaQueryWrapper<SupportTicketEntity>().eq(SupportTicketEntity::getWorkspaceId, workspaceId).eq(status != null, SupportTicketEntity::getStatus, status).eq(assigneeId != null, SupportTicketEntity::getAssigneeAccountId, assigneeId).orderByDesc(SupportTicketEntity::getCreatedAt);
        return tickets.selectPage(new Page<>(page, size), query);
    }
    public SupportTicketEntity claimTicket(Long id, UUID operatorId, String operatorName) {
        if (operatorId == null) throw new BusinessException(ErrorCode.FORBIDDEN);
        return lock.executeWithLock("lock:ticket:claim:" + id, Duration.ofSeconds(30), () -> transactions.execute(status -> {
            var t = require(id); if ((t.getStatus() != TicketStatus.OPEN && t.getStatus() != TicketStatus.REOPENED) || t.getAssigneeAccountId() != null) throw new BusinessException(ErrorCode.CONFLICT);
            TicketStatus from=t.getStatus(); t.setAssigneeAccountId(operatorId); t.setStatus(TicketStatus.ASSIGNED); save(t); recordTransition(id, from, t.getStatus(), operatorId, operatorName, null); evictAfterCommit(id); return t;
        }));
    }
    @Transactional
    public SupportTicketEntity transitionStatus(Long id, TicketStatus target, UUID operatorId, String operatorName, String reason) {
        var t=require(id); TicketStatus from=t.getStatus(); if (!from.canTransitionTo(target)) throw new BusinessException(ErrorCode.INVALID_STATE_TRANSITION);
        t.setStatus(target); OffsetDateTime now=OffsetDateTime.now(ZoneOffset.UTC); if (target == TicketStatus.RESOLVED) t.setResolvedAt(now); if (target == TicketStatus.CLOSED) t.setClosedAt(now);
        save(t); recordTransition(id, from, target, operatorId, operatorName, reason); evictAfterCommit(id); return t;
    }
    @Transactional
    public TicketCommentEntity addComment(Long id, UUID authorId, String authorName, String content, String type) {
        require(id); var c=new TicketCommentEntity(); c.setTicketId(id); c.setAuthorAccountId(authorId); c.setAuthorName(name(authorName)); c.setContent(content); c.setCommentType(type == null || type.isBlank() ? "COMMENT" : type); c.setCreatedAt(OffsetDateTime.now(ZoneOffset.UTC)); comments.insert(c); evictAfterCommit(id); return c;
    }
    @Transactional
    public SupportTicketEntity adoptRagSuggestion(Long id, UUID operatorId, String operatorName) {
        var t=require(id); if (t.getRagStatus()!=RagSuggestionStatus.READY || t.getRagSuggestion()==null || t.getRagSuggestion().isBlank()) throw new BusinessException(ErrorCode.CONFLICT);
        t.setRagStatus(RagSuggestionStatus.ADOPTED); save(t); addComment(id, operatorId, operatorName, t.getRagSuggestion(), "RAG_ADOPTED"); evictAfterCommit(id); return t;
    }
    public void refreshRag(Long id, String traceId) {
        var original=tickets.selectById(id); if (original==null || (original.getRagStatus()!=RagSuggestionStatus.PENDING && original.getRagStatus()!=RagSuggestionStatus.DEGRADED)) return;
        RagSuggestionResult result;
        try { result=rag.suggestForTicket(original.getWorkspaceId(), original.getTitle(), original.getDescription(), traceId); } catch (RuntimeException e) { result=RagSuggestionResult.degraded("Gateway failure", 0); }
        final RagSuggestionResult value=result;
        transactions.executeWithoutResult(status -> { var t=tickets.selectById(id); if (t==null || (t.getRagStatus()!=RagSuggestionStatus.PENDING && t.getRagStatus()!=RagSuggestionStatus.DEGRADED)) return; t.setRagStatus(RagSuggestionStatus.valueOf(value.status().name())); t.setRagSuggestion(value.answer()); t.setRagCitationsJson(value.citationsJson()); if (tickets.updateById(t)>0) evictAfterCommit(id); });
    }
    private void markDegraded(Long id) { transactions.executeWithoutResult(s -> { var t=tickets.selectById(id); if (t != null && t.getRagStatus()==RagSuggestionStatus.PENDING) { t.setRagStatus(RagSuggestionStatus.DEGRADED); if (tickets.updateById(t)>0) evictAfterCommit(id); } }); }
    private SupportTicketEntity require(Long id) { var t=tickets.selectById(id); if (t==null) throw new BusinessException(ErrorCode.NOT_FOUND); return t; }
    private void save(SupportTicketEntity t) { t.setUpdatedAt(OffsetDateTime.now(ZoneOffset.UTC)); if (tickets.updateById(t)==0) throw new BusinessException(ErrorCode.CONFLICT); }
    private void recordTransition(Long id, TicketStatus from, TicketStatus to, UUID operator, String name, String reason) { var tr=new TicketTransitionEntity(); tr.setTicketId(id); tr.setFromStatus(from); tr.setToStatus(to); tr.setOperatorAccountId(operator); tr.setOperatorName(name(name)); tr.setReason(reason); tr.setCreatedAt(OffsetDateTime.now(ZoneOffset.UTC)); transitions.insert(tr); }
    private static String name(String name) { return name == null || name.isBlank() ? "system" : name; }
    private void evictAfterCommit(Long id) { if (TransactionSynchronizationManager.isSynchronizationActive()) TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() { @Override public void afterCommit() { cache.evict("ticket", id.toString()); } }); else cache.evict("ticket", id.toString()); }
}
