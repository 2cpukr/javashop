package com.javaboard.shop;

import com.javaboard.support.TestDatabaseGuard;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.core.io.support.SpringFactoriesLoader;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 이 저장소의 테스트도 javaboard의 TestDatabaseGuard(실제 DB를 가리키면 테스트를 멈춤)를 거칩니다.
 * src/test/resources/META-INF/spring.factories에서 빠지면 .env를 불러온 셸의 테스트가 실제 DB를 지울 수 있습니다.
 */
class TestDatabaseGuardRegistrationTest {

    @Test
    void everyTestContextGetsTheCoreDatabaseGuard() {
        var initializers = SpringFactoriesLoader.forDefaultResourceLocation().load(ApplicationContextInitializer.class);
        assertThat(initializers).hasAtLeastOneElementOfType(TestDatabaseGuard.class);
    }
}
