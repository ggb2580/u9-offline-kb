package com.u9.kb.log.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.u9.kb.common.PageResult;
import com.u9.kb.log.entity.OperationLog;
import com.u9.kb.log.mapper.OperationLogMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;

@Service
public class OperationLogService {

    private static final DateTimeFormatter[] FORMATTERS = {
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"),
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss"),
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm")
    };

    private final OperationLogMapper mapper;

    public OperationLogService(OperationLogMapper mapper) {
        this.mapper = mapper;
    }

    public void record(OperationLog log) {
        if (log.getCreatedAt() == null) {
            log.setCreatedAt(LocalDateTime.now());
        }
        mapper.insert(log);
    }

    private LocalDateTime parseDateTime(String value, boolean endOfDay) {
        String text = value.trim().replace("T", " ");
        for (DateTimeFormatter formatter : FORMATTERS) {
            try {
                return LocalDateTime.parse(text, formatter);
            } catch (DateTimeParseException ignored) {
            }
        }
        try {
            LocalDate date = LocalDate.parse(text);
            return endOfDay ? date.atTime(LocalTime.MAX) : date.atStartOfDay();
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("时间格式不正确: " + value);
        }
    }

    private LambdaQueryWrapper<OperationLog> buildQuery(String operator, String ip, String module,
                                                         String status, String start, String end) {
        LambdaQueryWrapper<OperationLog> qw = new LambdaQueryWrapper<>();
        if (operator != null && !operator.isBlank()) {
            qw.like(OperationLog::getOperator, operator.trim());
        }
        if (ip != null && !ip.isBlank()) {
            qw.like(OperationLog::getIp, ip.trim());
        }
        if (module != null && !module.isBlank()) {
            qw.eq(OperationLog::getModule, module.trim());
        }
        if (status != null && !status.isBlank()) {
            qw.eq(OperationLog::getStatus, Integer.parseInt(status.trim()));
        }
        if (start != null && !start.isBlank()) {
            qw.ge(OperationLog::getCreatedAt, parseDateTime(start, false));
        }
        if (end != null && !end.isBlank()) {
            qw.le(OperationLog::getCreatedAt, parseDateTime(end, true));
        }
        return qw;
    }

    public PageResult<OperationLog> page(int current, int size, String operator, String ip,
                                         String module, String status, String start, String end) {
        LambdaQueryWrapper<OperationLog> qw = buildQuery(operator, ip, module, status, start, end);
        long total = mapper.selectCount(qw);
        qw.orderByDesc(OperationLog::getCreatedAt);
        long safeSize = Math.min(Math.max(1, size), 1000L);
        long safeCurrent = Math.min(Math.max(1, current), 1_000_000L);
        qw.last("limit " + (safeCurrent - 1) * safeSize + "," + safeSize);
        List<OperationLog> records = mapper.selectList(qw);

        PageResult<OperationLog> result = new PageResult<>();
        result.setTotal(total);
        result.setCurrent(current);
        result.setSize(size);
        result.setRecords(records);
        return result;
    }

    public List<OperationLog> recent(int limit) {
        return mapper.selectList(new LambdaQueryWrapper<OperationLog>()
                .orderByDesc(OperationLog::getCreatedAt).last("limit " + limit));
    }
}
