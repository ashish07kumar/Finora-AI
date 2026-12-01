package com.moneyhad.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class EmailService {

    @Autowired
    private JavaMailSender mailSender;

    @Value("${spring.mail.username:}")
    private String senderAddress;

    public void sendOtpEmail(String toEmail, String otp) {

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(senderAddress);
        message.setTo(toEmail);
        message.setSubject("Finora AI — Email Verification");

        message.setText(
                "Welcome to Finora AI!\n" +
                "Track Smart. Spend Wisely. Grow Confidently.\n\n" +
                "Your verification OTP is: " + otp +
                "\n\nThis OTP expires in 10 minutes. Do not share it with anyone."
        );

        mailSender.send(message);
    }
}