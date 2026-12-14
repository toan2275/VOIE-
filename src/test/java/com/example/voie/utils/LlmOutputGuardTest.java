package com.example.voie.utils;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LlmOutputGuardTest {

    @Test
    @DisplayName("BR-2.2: Accepts LLM rewrite when phone digit clusters match source exactly")
    void acceptsMatchingPhones() {
        String raw = "ship e 2 black tee sdt 0912.345.678";
        String offline = "ship e 2 áo thun black số điện thoại 0912.345.678";
        String candidate = "Giao cho mình 2 áo thun đen, số điện thoại 0912345678";

        assertThat(LlmOutputGuard.passesPhoneGuard(raw, offline, candidate)).isTrue();
    }

    @Test
    @DisplayName("BR-2.2: Rejects hallucinated or mutated phone digit clusters from LLM output")
    void rejectsMutatedPhone() {
        String raw = "cho e 1 ao polo den sdt 0912345678";
        String offline = "cho e 1 áo polo đen số điện thoại 0912345678";
        String hallucinated = "Cho em 1 áo polo đen, số điện thoại 0999888777";

        assertThat(LlmOutputGuard.passesPhoneGuard(raw, offline, hallucinated)).isFalse();
    }

    @Test
    @DisplayName("BR-2.2: Rejects unsolicited phone invention when customer never gave a phone number")
    void rejectsInventedPhoneWhenMissing() {
        String raw = "shop co ao polo den sz L ko";
        String offline = "shop có áo polo đen size L không";
        String invented = "Shop có áo polo đen size L không, SĐT 0987654321";

        assertThat(LlmOutputGuard.passesPhoneGuard(raw, offline, invented)).isFalse();
    }

    @Test
    @DisplayName("BR-2.2: Order confirmation guard verifies phone and VND total")
    void validatesOrderConfirmationTotalsAndPhone() {
        String msgValid = "Dạ shop chốt 2 Áo thun Đen size L, SĐT 0912345678, tổng tiền 318.000đ.";
        String msgWrongTotal = "Dạ shop chốt 2 Áo thun Đen size L, SĐT 0912345678, tổng tiền 200.000đ.";

        assertThat(LlmOutputGuard.passesOrderConfirmationGuard("0912.345.678", 318000, msgValid)).isTrue();
        assertThat(LlmOutputGuard.passesOrderConfirmationGuard("0912.345.678", 318000, msgWrongTotal)).isFalse();
    }
}
