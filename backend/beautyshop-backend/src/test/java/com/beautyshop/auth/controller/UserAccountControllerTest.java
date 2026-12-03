package com.beautyshop.auth.controller;

import com.beautyshop.auth.service.UserAccountService;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import static org.hamcrest.Matchers.is;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup;

class UserAccountControllerTest {

    @Test
    void returnsReadableReasonWhenAccountCreationFails() throws Exception {
        UserAccountService accountService = mock(UserAccountService.class);
        when(accountService.createAccount(anyMap()))
                .thenThrow(new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Mật khẩu tạm phải có ít nhất một chữ hoa."
                ));
        MockMvc mockMvc = standaloneSetup(
                new UserAccountController(accountService)
        ).build();

        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath(
                        "$.message",
                        is("Mật khẩu tạm phải có ít nhất một chữ hoa.")
                ));
    }
}
