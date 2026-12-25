package com.banking;

import org.springframework.stereotype.Service;

import java.math.BigDecimal;

@Service
public class BankService implements BankingService {

   private Bank bank;

    public BankService(Bank bank){

        this.bank = bank;
    }

    @Override
    public void transfer(String sourceActNum, String destActNum, BigDecimal amount){
        Account source = bank.getAccount(sourceActNum);
        Account destination = bank.getAccount(destActNum);

        source.withdraw(amount);
        destination.deposit(amount);
    }

    public int getAccountCount(){
        return bank.getAccounts().size();
    }
    
}
