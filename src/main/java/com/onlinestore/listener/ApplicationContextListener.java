package com.onlinestore.listener;

import com.onlinestore.config.DatabaseConfig;
import com.onlinestore.config.JdbcTransactionManager;
import com.onlinestore.config.MailConfig;
import com.onlinestore.config.ProductImageStorageConfig;
import com.onlinestore.dao.EmailVerificationTokenDao;
import com.onlinestore.dao.ProductAuditLogDao;
import com.onlinestore.dao.ProductDao;
import com.onlinestore.dao.ProductImageDao;
import com.onlinestore.dao.UserDao;
import com.onlinestore.dao.jdbc.JdbcProductDao;
import com.onlinestore.dao.jdbc.JdbcCategoryDao;
import com.onlinestore.dao.jdbc.JdbcProductAuditLogDao;
import com.onlinestore.dao.jdbc.JdbcProductImageDao;
import com.onlinestore.dao.jdbc.JdbcEmailVerificationTokenDao;
import com.onlinestore.dao.jdbc.JdbcUserDao;
import com.onlinestore.service.account.AccountService;
import com.onlinestore.service.auth.AuthenticationService;
import com.onlinestore.service.cart.CartService;
import com.onlinestore.service.category.CategoryService;
import com.onlinestore.service.mail.EmailSender;
import com.onlinestore.service.mail.SmtpEmailSender;
import com.onlinestore.service.product.ProductService;
import com.onlinestore.service.product.storage.LocalProductImageStorage;
import com.onlinestore.service.product.storage.ProductImageStorage;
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
        ProductImageDao productImageDao = new JdbcProductImageDao(dataSource);
        ProductAuditLogDao productAuditLogDao = new JdbcProductAuditLogDao(dataSource);
        UserDao userDao = new JdbcUserDao(dataSource);
        EmailVerificationTokenDao tokenDao = new JdbcEmailVerificationTokenDao(dataSource);
        PasswordHasher passwordHasher = new BcryptPasswordHasher();
        VerificationTokenCodec tokenCodec = new VerificationTokenCodec();
        TransactionManager transactionManager = new JdbcTransactionManager(dataSource);
        MailConfig mailConfig = MailConfig.fromEnvironment();
        EmailSender emailSender = new SmtpEmailSender(mailConfig);
        Clock clock = Clock.systemUTC();
        ProductImageStorage productImageStorage = new LocalProductImageStorage(
                ProductImageStorageConfig.resolveStorageDirectory()
        );
        ProductService productService = new ProductService(
                productDao,
                productImageDao,
                productAuditLogDao,
                transactionManager,
                productImageStorage
        );
        CartService cartService = new CartService(productDao);
        AuthenticationService authenticationService = new AuthenticationService(userDao, passwordHasher);
        AccountService accountService = new AccountService(
                userDao,
                tokenDao,
                passwordHasher,
                emailSender,
                transactionManager,
                tokenCodec,
                clock,
                mailConfig.applicationBaseUrl()
        );
        context.setAttribute(ApplicationContextKeys.DATA_SOURCE, dataSource);
        context.setAttribute(ApplicationContextKeys.PRODUCT_SERVICE, productService);
        context.setAttribute(ApplicationContextKeys.PRODUCT_IMAGE_STORAGE, productImageStorage);
        context.setAttribute(ApplicationContextKeys.CATEGORY_SERVICE, new CategoryService(new JdbcCategoryDao(dataSource)));
        context.setAttribute(ApplicationContextKeys.CART_SERVICE, cartService);
        context.setAttribute(ApplicationContextKeys.AUTHENTICATION_SERVICE, authenticationService);
        context.setAttribute(ApplicationContextKeys.ACCOUNT_SERVICE, accountService);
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

