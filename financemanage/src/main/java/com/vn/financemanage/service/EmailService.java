package com.vn.financemanage.service;

import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class EmailService {

    private final JavaMailSender mailSender;

    @Value("${spring.mail.username}")
    private String fromEmail;

    public EmailService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    public void sendOtp(String toEmail, String otp) {
        SimpleMailMessage message = new SimpleMailMessage();

        message.setFrom(fromEmail);
        message.setTo(toEmail);
        message.setSubject("FinanceManage - Mã OTP đặt lại mật khẩu");
        message.setText(
                "Xin chào,\n\n"
                + "Mã OTP đặt lại mật khẩu FinanceManage của bạn là: "
                + otp + "\n\n"
                + "Mã có hiệu lực trong 15 phút và chỉ được sử dụng một lần.\n"
                + "Nếu bạn không yêu cầu đặt lại mật khẩu, hãy bỏ qua email này."
        );

        mailSender.send(message);
    }

    // Gửi OTP xác thực thay đổi email
    public void sendChangeEmailOtp(String toEmail, String otp) {

        SimpleMailMessage message = new SimpleMailMessage();

        message.setFrom(fromEmail);
        message.setTo(toEmail);
        message.setSubject("FinanceManage - Xác thực thay đổi email");

        message.setText(
                "Xin chào,\n\n"
                + "Bạn vừa yêu cầu thay đổi địa chỉ email tài khoản FinanceManage.\n\n"
                + "Mã OTP xác thực của bạn là: " + otp + "\n\n"
                + "Mã OTP có hiệu lực trong 5 phút và chỉ được sử dụng một lần.\n"
                + "Nếu bạn không thực hiện yêu cầu này, hãy bỏ qua email này."
        );

        mailSender.send(message);
    }
    public void sendRegistrationOtp(String toEmail, String otp) {
        SimpleMailMessage message = new SimpleMailMessage();

        message.setFrom(fromEmail);
        message.setTo(toEmail);
        message.setSubject("FinanceManage - Xác thực đăng ký tài khoản");

        message.setText(
            "Xin chào,\n\n" +
            "Bạn đã thực hiện đăng ký tài khoản FinanceManage.\n" +
            "Mã OTP xác thực email của bạn là: " + otp + "\n\n" +
            "Mã OTP có hiệu lực trong 10 phút.\n" +
            "Vui lòng không chia sẻ mã này với bất kỳ ai.\n\n" +
            "Nếu bạn không thực hiện đăng ký, vui lòng bỏ qua email này.\n\n" +
            "Trân trọng,\n" +
            "FinanceManage"
        );

        mailSender.send(message);
    }
}