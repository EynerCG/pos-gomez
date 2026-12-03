package co.posgomez.application.security;

import co.posgomez.application.Fakes;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LoginThrottleTest {

    final Fakes.TestClock clock = new Fakes.TestClock();
    final LoginThrottle throttle = new LoginThrottle(clock);

    @Test
    void blocksAnAddressAfterTooManyFailures() {
        for (int i = 0; i < LoginThrottle.MAX_FAILURES - 1; i++) {
            throttle.check("10.0.0.1");
            throttle.failed("10.0.0.1");
        }
        assertThatCode(() -> throttle.check("10.0.0.1")).doesNotThrowAnyException();
        throttle.failed("10.0.0.1");
        assertThatThrownBy(() -> throttle.check("10.0.0.1"))
                .isInstanceOf(LoginThrottle.TooManyAttemptsException.class)
                .hasMessageContaining("15 minutos")
                .satisfies(e -> assertThat(((LoginThrottle.TooManyAttemptsException) e).retryAfter())
                        .isEqualTo(LoginThrottle.BLOCK));
        // Other addresses are not affected.
        assertThatCode(() -> throttle.check("10.0.0.2")).doesNotThrowAnyException();

        clock.advance(LoginThrottle.BLOCK);
        assertThatCode(() -> throttle.check("10.0.0.1")).doesNotThrowAnyException();
        throttle.failed("10.0.0.1");
        assertThatCode(() -> throttle.check("10.0.0.1")).doesNotThrowAnyException();
    }

    @Test
    void failuresOutsideTheWindowStartAgain() {
        for (int i = 0; i < LoginThrottle.MAX_FAILURES - 1; i++) {
            throttle.failed(null);
        }
        clock.advance(LoginThrottle.WINDOW.plus(Duration.ofSeconds(1)));
        throttle.failed(null);
        assertThatCode(() -> throttle.check("")).doesNotThrowAnyException();
    }

    @Test
    void forgetsOldAddressesWhenThereAreMany() {
        for (int i = 0; i <= LoginThrottle.CLEANUP_THRESHOLD; i++) {
            throttle.failed("a" + i);
        }
        clock.advance(LoginThrottle.WINDOW.plus(LoginThrottle.BLOCK));
        throttle.failed("new");
        assertThatCode(() -> throttle.check("a1")).doesNotThrowAnyException();
    }
}
