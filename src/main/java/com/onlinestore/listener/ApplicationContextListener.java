package com.onlinestore.listener;

import com.onlinestore.config.DatabaseConfig;
import com.onlinestore.config.JdbcTransactionManager;
import com.onlinestore.config.MailConfig;
import com.onlinestore.dao.EmailVerificationTokenDao;
import com.onlinestore.dao.ProductDao;
import com.onlinestore.dao.UserDao;
import com.onlinestore.dao.jdbc.JdbcProductDao;
import com.onlinestore.dao.jdbc.JdbcEmailVerificationTokenDao;
import com.onlinestore.dao.jdbc.JdbcUserDao;
import com.onlinestore.service.AuthenticationService;
import com.onlinestore.service.EmailVerificationService;
import com.onlinestore.service.ProductService;
import com.onlinestore.service.RegistrationService;
import com.onlinestore.service.mail.EmailSender;
import com.onlinestore.service.mail.SmtpEmailSender;
import com.onlinestore.service.security.BcryptPasswordHasher;
import com.onlinestore.service.security.PasswordHasher;
import com.onlinestore.service.security.VerificationTokenCodec;
import com.onlinestore.service.transaction.TransactionManager;
import com.zaxxer.hikari.HikariDataSource;
import jakarta.servlet.ServletContext;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;

import java.time.Clock;

@WebListener
public class ApplicationContextListener implements ServletContextListener {
    @Override
    public void contextInitialized(ServletContextEvent event) {
        ServletContext context = event.getServletContext();
        HikariDataSource dataSource = DatabaseConfig.createDataSource();
        ProductDao productDao = new JdbcProductDao(dataSource);
        UserDao userDao = new JdbcUserDao(dataSource);
        EmailVerificationTokenDao tokenDao = new JdbcEmailVerificationTokenDao(dataSource);
        PasswordHasher passwordHasher = new BcryptPasswordHasher();
        VerificationTokenCodec tokenCodec = new VerificationTokenCodec();
        TransactionManager transactionManager = new JdbcTransactionManager(dataSource);
        MailConfig mailConfig = MailConfig.fromEnvironment();
        EmailSender emailSender = new SmtpEmailSender(mailConfig);
        Clock clock = Clock.systemUTC();
        ProductService productService = new ProductService(productDao);
        AuthenticationService authenticationService = new AuthenticationService(userDao, passwordHasher);
        RegistrationService registrationService = new RegistrationService(
                userDao,
                tokenDao,
                passwordHasher,
                emailSender,
                transactionManager,
                tokenCodec,
                clock,
                mailConfig.applicationBaseUrl()
        );
        EmailVerificationService emailVerificationService = new EmailVerificationService(
                userDao,
                tokenDao,
                emailSender,
                transactionManager,
                tokenCodec,
                clock,
                mailConfig.applicationBaseUrl()
        );

        context.setAttribute(ApplicationContextKeys.DATA_SOURCE, dataSource);
        context.setAttribute(ApplicationContextKeys.PRODUCT_SERVICE, productService);
        context.setAttribute(ApplicationContextKeys.AUTHENTICATION_SERVICE, authenticationService);
        context.setAttribute(ApplicationContextKeys.REGISTRATION_SERVICE, registrationService);
        context.setAttribute(
                ApplicationContextKeys.EMAIL_VERIFICATION_SERVICE,
                emailVerificationService
        );
        context.log("Serein Online Store initialized.");
    }

    @Override
    public void contextDestroyed(ServletContextEvent event) {
        Object value = event.getServletContext().getAttribute(ApplicationContextKeys.DATA_SOURCE);
        if (value instanceof HikariDataSource dataSource) {
            dataSource.close();
        }
    }
}

