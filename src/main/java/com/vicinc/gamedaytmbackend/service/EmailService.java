package com.vicinc.gamedaytmbackend.service;

import com.vicinc.gamedaytmbackend.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final JavaMailSender mailSender;
    private final AppProperties appProperties;
    private final String mailHost;

    public EmailService(
            @Autowired(required = false) JavaMailSender mailSender,
            AppProperties appProperties,
            @Value("${spring.mail.host:}") String mailHost
    ) {
        this.mailSender = mailSender;
        this.appProperties = appProperties;
        this.mailHost = mailHost;
    }

    public EmailDispatchResult sendActivationInvite(
            String toEmail,
            String displayName,
            String username,
            String activationUrl
    ) {
        if (toEmail == null || toEmail.isBlank()) {
            return new EmailDispatchResult(false, "Geen e-mailadres opgegeven; deel de activatielink handmatig.");
        }
        if (mailSender == null || mailHost == null || mailHost.isBlank()) {
            log.info("SMTP niet geconfigureerd (MAIL_HOST leeg). Activatielink voor @{} gegenereerd: {}", username, activationUrl);
            return new EmailDispatchResult(false, "SMTP is niet geconfigureerd; kopieer en deel de activatielink handmatig.");
        }

        try {
            SimpleMailMessage message = new SimpleMailMessage();
            String from = appProperties.getMailFrom();
            if (from != null && !from.isBlank()) {
                message.setFrom(from);
            }
            message.setTo(toEmail.trim());
            message.setSubject("Welkom bij GameDay™ — Activeer je spelersaccount");
            message.setText("""
                    Hoi %s,

                    Je bent uitgenodigd voor het GameDay™ weekend!
                    Gebruikersnaam: @%s

                    Open de onderstaande link om je account te activeren, je wachtwoord in te stellen en akkoord te gaan met de spelregels / voorwaarden:
                    %s

                    Veel succes en veel plezier!
                    Team GameDay™
                    """.formatted(displayName, username, activationUrl));
            mailSender.send(message);
            return new EmailDispatchResult(true, "Activatie-e-mail verstuurd naar " + toEmail.trim());
        } catch (Exception ex) {
            log.warn("Verzenden van activatie-e-mail naar {} mislukt: {}", toEmail, ex.getMessage());
            return new EmailDispatchResult(false, "E-mail kon niet via SMTP worden verstuurd (" + ex.getMessage() + "); deel de activatielink handmatig.");
        }
    }

    public record EmailDispatchResult(boolean sent, String statusMessage) {
    }
}
