package com.library.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/** The demo accounts in the migrations log in with the passwords the README gives. */
class SeedPasswordsTest {

    private static final Pattern ROW = Pattern.compile("'([^']+@library\\.local)',\\s*'(\\$2[aby]\\$[^']+)'");

    @ParameterizedTest(name = "{1} / {2}")
    @CsvSource({
            "V2__auth_users.sql, admin@library.local, Admin@123",
            "V14__demo_data.sql, librarian@library.local, Password@123",
            "V14__demo_data.sql, member1@library.local, Password@123",
            "V14__demo_data.sql, member2@library.local, Password@123",
            "V14__demo_data.sql, member3@library.local, Password@123",
    })
    void seededHashMatchesTheDocumentedPassword(String migration, String email, String password) throws IOException {
        assertThat(new BCryptPasswordEncoder().matches(password, hashOf(migration, email))).isTrue();
    }

    private static String hashOf(String migration, String email) throws IOException {
        try (InputStream in = SeedPasswordsTest.class.getResourceAsStream("/db/migration/" + migration)) {
            assertThat(in).as(migration).isNotNull();
            Matcher matcher = ROW.matcher(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            List<String> hashes = matcher.results().filter(m -> m.group(1).equals(email)).map(m -> m.group(2)).toList();
            assertThat(hashes).as(email).hasSize(1);
            return hashes.get(0);
        }
    }
}
