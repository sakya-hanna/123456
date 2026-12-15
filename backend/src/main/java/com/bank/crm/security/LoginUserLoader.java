package com.bank.crm.security;

public interface LoginUserLoader {

    LoginUser loadActiveUserById(Long userId);
}
