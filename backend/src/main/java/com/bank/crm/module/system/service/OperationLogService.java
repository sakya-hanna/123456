package com.bank.crm.module.system.service;

import com.bank.crm.common.PageResult;
import com.bank.crm.module.system.entity.SysOperationLog;
import com.bank.crm.module.system.mapper.SysOperationLogMapper;
import com.bank.crm.security.AuthContext;
import com.bank.crm.security.LoginUser;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class OperationLogService {

    private final SysOperationLogMapper operationLogMapper;

    public void record(String module, String action, String targetDesc) {
        SysOperationLog log = new SysOperationLog();
        LoginUser user = AuthContext.get();
        if (user != null) {
            log.setOperatorId(user.getUserId());
            log.setOperatorName(user.getRealName());
        } else {
            log.setOperatorName("系统任务");
        }
        log.setModule(module);
        log.setAction(action);
        log.setTargetDesc(targetDesc);
        log.setIpAddress(resolveClientIp());
        log.setCreatedAt(LocalDateTime.now());
        operationLogMapper.insert(log);
    }

    public PageResult<SysOperationLog> pageLogs(int pageNum, int pageSize, String module, String keyword) {
        LambdaQueryWrapper<SysOperationLog> qw = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(module)) {
            qw.eq(SysOperationLog::getModule, module.trim());
        }
        if (StringUtils.hasText(keyword)) {
            String kw = keyword.trim();
            qw.and(w -> w.like(SysOperationLog::getOperatorName, kw)
                    .or().like(SysOperationLog::getAction, kw)
                    .or().like(SysOperationLog::getTargetDesc, kw));
        }
        qw.orderByDesc(SysOperationLog::getCreatedAt).orderByDesc(SysOperationLog::getId);
        return PageResult.of(operationLogMapper.selectPage(new Page<>(pageNum, pageSize), qw));
    }

    private String resolveClientIp() {
        var attrs = RequestContextHolder.getRequestAttributes();
        if (attrs instanceof ServletRequestAttributes sra) {
            HttpServletRequest req = sra.getRequest();
            String forwarded = req.getHeader("X-Forwarded-For");
            if (StringUtils.hasText(forwarded)) {
                return forwarded.split(",")[0].trim();
            }
            return req.getRemoteAddr();
        }
        return "127.0.0.1";
    }
}
