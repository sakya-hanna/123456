package com.bank.crm.module.auth.dto;

import com.bank.crm.security.LoginUser;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class LoginResponse {

    private String token;
    private LoginUser user;
}
