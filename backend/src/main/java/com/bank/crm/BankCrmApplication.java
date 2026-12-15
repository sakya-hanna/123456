package com.bank.crm;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@MapperScan("com.bank.crm.module.**.mapper")
public class BankCrmApplication {

    public static void main(String[] args) {
        SpringApplication.run(BankCrmApplication.class, args);
    }
}
