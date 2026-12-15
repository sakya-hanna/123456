package com.bank.crm.module.churn.job;

import com.bank.crm.module.churn.dto.ChurnScanResultVO;
import com.bank.crm.module.churn.service.ChurnService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 每日凌晨 02:00 自动扫描超期未产生业务交易的正式客户并生成流失预警
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ChurnWarningJob {

    private final ChurnService churnService;

    @Scheduled(cron = "0 0 2 * * ?")
    public void runDailyChurnScan() {
        ChurnScanResultVO result = churnService.executeSystemScan();
        log.info("每日客户流失预警扫描完成，新增预警客户 {} 户：{}",
                result.getScannedCount(), result.getNewCustomerNames());
    }
}
