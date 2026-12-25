package com.banking.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/banking")
public class BankingController {

    @GetMapping
    public String welcome(){
        return "Welcome to home!";
    }

    @GetMapping("/abc")
    public String abcTest(){
        return "Working";
    }
@GetMapping("/health")
    public String healthCheck(){
 return "Your health is good";
}
}
