package com.u9.kb.knowledge.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.u9.kb.knowledge.entity.AiFeedback;
import com.u9.kb.knowledge.entity.KnowledgeDoc;
import com.u9.kb.knowledge.entity.KnowledgeFaq;
import com.u9.kb.knowledge.mapper.AiFeedbackMapper;
import com.u9.kb.knowledge.mapper.KnowledgeDocMapper;
import com.u9.kb.knowledge.mapper.KnowledgeFaqMapper;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class FeedbackService {

    private final AiFeedbackMapper feedbackMapper;
    private final KnowledgeDocMapper docMapper;
    private final KnowledgeFaqMapper faqMapper;
    private final KnowledgeService knowledgeService;

    public FeedbackService(AiFeedbackMapper feedbackMapper, KnowledgeDocMapper docMapper,
                           KnowledgeFaqMapper faqMapper, KnowledgeService knowledgeService) {
        this.feedbackMapper = feedbackMapper;
        this.docMapper = docMapper;
        this.faqMapper = faqMapper;
        this.knowledgeService = knowledgeService;
    }

    public AiFeedback submit(AiFeedback feedback) {
        feedback.setId(null);
        feedback.setStatus("PENDING");
        feedback.setCreatedAt(null);
        feedback.setUpdatedAt(null);
        feedback.setDeleted(0);
        feedbackMapper.insert(feedback);
        return feedback;
    }

    public List<AiFeedback> list(String status) {
        LambdaQueryWrapper<AiFeedback> q = new LambdaQueryWrapper<>();
        if (status != null && !status.isBlank()) q.eq(AiFeedback::getStatus, status);
        q.orderByDesc(AiFeedback::getId);
        return feedbackMapper.selectList(q);
    }

    public void reject(Long id) {
        AiFeedback f = feedbackMapper.selectById(id);
        if (f == null) return;
        f.setStatus("REJECTED");
        feedbackMapper.updateById(f);
    }

    public KnowledgeDoc approveAsDoc(Long id) {
        AiFeedback f = feedbackMapper.selectById(id);
        if (f == null) throw new IllegalArgumentException("反馈不存在");
        String content = correctionText(f);
        KnowledgeDoc doc = knowledgeService.createTextDoc("反馈沉淀：" + excerpt(f.getQuestion()), content);
        f.setStatus("APPROVED");
        f.setUpdatedAt(null);
        feedbackMapper.updateById(f);
        return doc;
    }

    public KnowledgeFaq approveAsFaq(Long id) {
        AiFeedback f = feedbackMapper.selectById(id);
        if (f == null) throw new IllegalArgumentException("反馈不存在");
        KnowledgeFaq faq = new KnowledgeFaq();
        faq.setDocId(null);
        faq.setQuestion(f.getQuestion());
        faq.setAnswer(correctionText(f));
        faq.setSource("FEEDBACK");
        faq.setEnabled(1);
        faqMapper.insert(faq);
        f.setStatus("APPROVED");
        f.setUpdatedAt(null);
        feedbackMapper.updateById(f);
        return faq;
    }

    private String correctionText(AiFeedback f) {
        String c = f.getCorrection();
        return (c != null && !c.isBlank()) ? c : f.getAnswer();
    }

    private String excerpt(String q) {
        String s = q == null ? "问答" : q.replaceAll("\\s+", " ").trim();
        return s.length() > 24 ? s.substring(0, 24) + "…" : s;
    }
}
