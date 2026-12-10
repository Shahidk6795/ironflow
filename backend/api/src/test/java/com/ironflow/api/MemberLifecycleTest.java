package com.ironflow.api;

import com.ironflow.api.dto.AuthResponse;
import com.ironflow.api.dto.MemberRequest;
import com.ironflow.api.dto.MemberResponse;
import com.ironflow.api.dto.PaymentResponse;
import com.ironflow.api.dto.RegisterGymRequest;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.client.RestClient;

import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class MemberLifecycleTest {

    @LocalServerPort
    private int port;

    private String randomPhone() {
        return "9" + ThreadLocalRandom.current().nextLong(100_000_000L, 999_999_999L);
    }

    private MemberRequest memberRequest(String phone, String paymentMode) {
        return new MemberRequest(
                "Lifecycle Member",
                phone,
                null,
                "Monthly",
                1500.0,
                LocalDate.now(),
                LocalDate.now().plusMonths(1),
                paymentMode
        );
    }

    @Test
    void deletedMemberPhoneCanBeReusedWhileActiveDuplicatesAreRejected() {
        RestClient client = RestClient.builder()
                .baseUrl("http://localhost:" + port)
                .build();

        AuthResponse gym = client.post()
                .uri("/api/auth/register-gym")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new RegisterGymRequest(
                        "Lifecycle Gym", "Owner", randomPhone(), "life_" + System.nanoTime(), "secret123"))
                .retrieve()
                .body(AuthResponse.class);
        assertThat(gym).isNotNull();

        String auth = "Bearer " + gym.token();
        String phone = randomPhone();

        // 1. Create a member paying by cash; the payment mode must be recorded as CASH
        MemberResponse first = client.post()
                .uri("/api/members")
                .header("Authorization", auth)
                .contentType(MediaType.APPLICATION_JSON)
                .body(memberRequest(phone, "CASH"))
                .retrieve()
                .body(MemberResponse.class);
        assertThat(first).isNotNull();

        List<PaymentResponse> firstPayments = client.get()
                .uri("/api/members/" + first.id() + "/payments")
                .header("Authorization", auth)
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
        assertThat(firstPayments).hasSize(1);
        assertThat(firstPayments.get(0).paymentMode()).isEqualTo("CASH");

        // 2. Same phone while the first member is still active -> 409 Conflict
        int duplicateStatus = client.post()
                .uri("/api/members")
                .header("Authorization", auth)
                .contentType(MediaType.APPLICATION_JSON)
                .body(memberRequest(phone, null))
                .exchange((req, res) -> res.getStatusCode().value());
        assertThat(duplicateStatus).isEqualTo(409);

        // 3. Soft-delete the first member
        int deleteStatus = client.delete()
                .uri("/api/members/" + first.id())
                .header("Authorization", auth)
                .exchange((req, res) -> res.getStatusCode().value());
        assertThat(deleteStatus).isEqualTo(204);

        // 4. Re-registering the same phone must now succeed (regression: used to hit a DB unique constraint -> 500)
        MemberResponse second = client.post()
                .uri("/api/members")
                .header("Authorization", auth)
                .contentType(MediaType.APPLICATION_JSON)
                .body(memberRequest(phone, null))
                .retrieve()
                .body(MemberResponse.class);
        assertThat(second).isNotNull();
        assertThat(second.id()).isNotEqualTo(first.id());

        // 5. No payment mode supplied -> defaults to UPI
        List<PaymentResponse> secondPayments = client.get()
                .uri("/api/members/" + second.id() + "/payments")
                .header("Authorization", auth)
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
        assertThat(secondPayments).hasSize(1);
        assertThat(secondPayments.get(0).paymentMode()).isEqualTo("UPI");
    }

    @Test
    void badInputReturnsClientErrorsNotServerErrors() {
        RestClient client = RestClient.builder()
                .baseUrl("http://localhost:" + port)
                .build();

        AuthResponse gym = client.post()
                .uri("/api/auth/register-gym")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new RegisterGymRequest(
                        "Input Gym", "Owner", randomPhone(), "input_" + System.nanoTime(), "secret123"))
                .retrieve()
                .body(AuthResponse.class);
        assertThat(gym).isNotNull();
        String auth = "Bearer " + gym.token();

        // Malformed JSON -> 400
        int malformedStatus = client.post()
                .uri("/api/members")
                .header("Authorization", auth)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{ this is not json")
                .exchange((req, res) -> res.getStatusCode().value());
        assertThat(malformedStatus).isEqualTo(400);

        // Unknown payment mode -> 400 validation error
        int badModeStatus = client.post()
                .uri("/api/members")
                .header("Authorization", auth)
                .contentType(MediaType.APPLICATION_JSON)
                .body(memberRequest(randomPhone(), "BITCOIN"))
                .exchange((req, res) -> res.getStatusCode().value());
        assertThat(badModeStatus).isEqualTo(400);

        // Non-numeric query parameter -> 400
        int badParamStatus = client.get()
                .uri("/api/members/expiring?days=abc")
                .header("Authorization", auth)
                .exchange((req, res) -> res.getStatusCode().value());
        assertThat(badParamStatus).isEqualTo(400);
    }

    @Test
    void healthEndpointIsPublic() {
        RestClient client = RestClient.builder()
                .baseUrl("http://localhost:" + port)
                .build();

        int status = client.get()
                .uri("/actuator/health")
                .exchange((req, res) -> res.getStatusCode().value());
        assertThat(status).isEqualTo(200);
    }
}
