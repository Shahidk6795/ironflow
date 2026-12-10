package com.ironflow.api;

import com.ironflow.api.dto.*;
import com.ironflow.api.repository.AdminUserRepository;
import com.ironflow.api.repository.GymRepository;
import com.ironflow.api.repository.MemberRepository;
import com.ironflow.api.repository.PaymentRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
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
class TenantIsolationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private AdminUserRepository adminUserRepository;

    @Autowired
    private GymRepository gymRepository;

    private String randomPhone() {
        return "9" + ThreadLocalRandom.current().nextLong(100_000_000L, 999_999_999L);
    }

    @Test
    void gymACannotReadModifyRenewOrDeleteGymBMember() {
        RestClient client = RestClient.builder()
                .baseUrl("http://localhost:" + port)
                .build();

        String suffix = String.valueOf(System.nanoTime());
        Long gymAId = null;
        Long gymBId = null;
        Long memberBId = null;
        String userA = "gyma_" + suffix;
        String userB = "gymb_" + suffix;

        try {
            // 1. Register Gym A and Gym B
            AuthResponse gymA = client.post()
                    .uri("/api/auth/register-gym")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new RegisterGymRequest("Alpha Gym", "Owner A", randomPhone(), userA, "secret123"))
                    .retrieve()
                    .body(AuthResponse.class);

            AuthResponse gymB = client.post()
                    .uri("/api/auth/register-gym")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new RegisterGymRequest("Beta Gym", "Owner B", randomPhone(), userB, "secret123"))
                    .retrieve()
                    .body(AuthResponse.class);

            assertThat(gymA).isNotNull();
            assertThat(gymB).isNotNull();
            gymAId = gymA.gymId();
            gymBId = gymB.gymId();

            // 2. Gym B creates a member
            MemberRequest memberReq = new MemberRequest(
                    "Rohan Sharma",
                    randomPhone(),
                    "rohan@example.com",
                    "Quarterly",
                    4000.0,
                    LocalDate.now(),
                    LocalDate.now().plusMonths(3),
                    null
            );

            MemberResponse memberB = client.post()
                    .uri("/api/members")
                    .header("Authorization", "Bearer " + gymB.token())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(memberReq)
                    .retrieve()
                    .body(MemberResponse.class);

            assertThat(memberB).isNotNull();
            memberBId = memberB.id();

            // 3. Gym A cannot see Gym B's member in its directory
            List<MemberResponse> gymAMembers = client.get()
                    .uri("/api/members")
                    .header("Authorization", "Bearer " + gymA.token())
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});

            assertThat(gymAMembers).isEmpty();

            // 4. Gym A cannot update Gym B's member (404 Not Found)
            int updateStatus = client.put()
                    .uri("/api/members/" + memberBId)
                    .header("Authorization", "Bearer " + gymA.token())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(memberReq)
                    .exchange((req, res) -> res.getStatusCode().value());

            assertThat(updateStatus).isEqualTo(404);

            // 5. Gym A cannot renew Gym B's member (404 Not Found)
            int renewStatus = client.post()
                    .uri("/api/members/" + memberBId + "/renew")
                    .header("Authorization", "Bearer " + gymA.token())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new RenewRequest("Annual", 13000.0, LocalDate.now().plusYears(1), "UPI"))
                    .exchange((req, res) -> res.getStatusCode().value());

            assertThat(renewStatus).isEqualTo(404);

            // 6. Gym A cannot read Gym B's payment history (404 Not Found)
            int paymentsStatus = client.get()
                    .uri("/api/members/" + memberBId + "/payments")
                    .header("Authorization", "Bearer " + gymA.token())
                    .exchange((req, res) -> res.getStatusCode().value());

            assertThat(paymentsStatus).isEqualTo(404);

            // 7. Gym A cannot delete Gym B's member (404 Not Found)
            int deleteStatus = client.delete()
                    .uri("/api/members/" + memberBId)
                    .header("Authorization", "Bearer " + gymA.token())
                    .exchange((req, res) -> res.getStatusCode().value());

            assertThat(deleteStatus).isEqualTo(404);

            // 8. Gym B's member is still intact
            List<MemberResponse> gymBMembers = client.get()
                    .uri("/api/members")
                    .header("Authorization", "Bearer " + gymB.token())
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});

            assertThat(gymBMembers).hasSize(1);
            assertThat(gymBMembers.get(0).id()).isEqualTo(memberBId);
        } finally {
            // Clean up test records so the database stays tidy
            if (memberBId != null) {
                paymentRepository.deleteAll(paymentRepository.findByMemberIdOrderByPaymentDateDescIdDesc(memberBId));
                memberRepository.deleteById(memberBId);
            }
            adminUserRepository.findByUsername(userA).ifPresent(adminUserRepository::delete);
            adminUserRepository.findByUsername(userB).ifPresent(adminUserRepository::delete);
            if (gymAId != null) gymRepository.deleteById(gymAId);
            if (gymBId != null) gymRepository.deleteById(gymBId);
        }
    }
}
