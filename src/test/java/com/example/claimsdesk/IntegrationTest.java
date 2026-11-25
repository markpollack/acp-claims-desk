package com.example.claimsdesk;

import com.example.claimsdesk.config.PostgresTestcontainer;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/** An integration test: the whole app, on PostgreSQL in a container, with the fake agent CLI. */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest(classes = ClaimsdeskApp.class)
@Import(PostgresTestcontainer.class)
@ActiveProfiles("test")
public @interface IntegrationTest {}
