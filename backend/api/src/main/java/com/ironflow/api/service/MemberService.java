package com.ironflow.api.service;

import com.ironflow.api.dto.*;
import com.ironflow.api.exception.DuplicateResourceException;
import com.ironflow.api.exception.ResourceNotFoundException;
import com.ironflow.api.model.Gym;
import com.ironflow.api.model.Member;
import com.ironflow.api.model.Payment;
import com.ironflow.api.repository.GymRepository;
import com.ironflow.api.repository.MemberRepository;
import com.ironflow.api.repository.PaymentRepository;
import com.ironflow.api.security.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class MemberService {

    private final MemberRepository memberRepository;
    private final PaymentRepository paymentRepository;
    private final GymRepository gymRepository;
    private final RestClient restClient = RestClient.builder()
            .requestFactory(new JdkClientHttpRequestFactory(
                    HttpClient.newBuilder()
                            .version(HttpClient.Version.HTTP_1_1)
                            .build()
            ))
            .build();

    @Value("${ironflow.n8n.welcome-webhook-url}")
    private String welcomeWebhookUrl;

    private Long requireGymId() {
        Long gymId = TenantContext.getGymId();
        if (gymId == null) {
            throw new IllegalStateException("Missing gym tenant context");
        }
        return gymId;
    }

    @Transactional(readOnly = true)
    public List<MemberResponse> getAllMembers() {
        return memberRepository.findByGymIdAndDeletedFalseOrderByIdDesc(requireGymId())
                .stream()
                .map(MemberResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<MemberResponse> getExpiringMembers(int days) {
        LocalDate targetDate = LocalDate.now().plusDays(days);
        Long gymId = TenantContext.getGymId();
        List<Member> expiring = (gymId != null)
                ? memberRepository.findByGymIdAndExpiryDateAndDeletedFalse(gymId, targetDate)
                : memberRepository.findByExpiryDateAndDeletedFalse(targetDate);
        return expiring.stream()
                .map(MemberResponse::from)
                .toList();
    }

    @Transactional
    public MemberResponse createMember(MemberRequest request) {
        Long gymId = requireGymId();
        String cleanPhone = request.phone().trim();

        if (memberRepository.existsByGymIdAndPhoneAndDeletedFalse(gymId, cleanPhone)) {
            throw new DuplicateResourceException(
                    "Member with phone " + cleanPhone + " already exists in your gym"
            );
        }

        Gym gym = gymRepository.findById(gymId)
                .orElseThrow(() -> new ResourceNotFoundException("Gym not found with id: " + gymId));

        LocalDate startDate = request.startDate() != null ? request.startDate() : LocalDate.now();
        Member member = Member.builder()
                .gym(gym)
                .fullName(request.fullName().trim())
                .phone(cleanPhone)
                .email(request.email() != null && !request.email().isBlank() ? request.email().trim() : null)
                .planName(request.planName().trim())
                .amountPaid(request.amountPaid())
                .startDate(startDate)
                .expiryDate(request.expiryDate())
                .build();

        Member savedMember = memberRepository.save(member);

        paymentRepository.save(Payment.builder()
                .member(savedMember)
                .planName(savedMember.getPlanName())
                .amount(savedMember.getAmountPaid())
                .paymentDate(startDate)
                .paymentMode("UPI")
                .type("NEW_JOINING")
                .build());

        MemberResponse response = MemberResponse.from(savedMember);
        triggerWelcomeWebhook(response);
        return response;
    }

    @Transactional
    public MemberResponse updateMember(Long id, MemberRequest request) {
        Long gymId = requireGymId();
        Member member = memberRepository.findByIdAndGymIdAndDeletedFalse(id, gymId)
                .orElseThrow(() -> new ResourceNotFoundException("Member not found with id: " + id));

        String cleanPhone = request.phone().trim();
        if (memberRepository.existsByGymIdAndPhoneAndIdNotAndDeletedFalse(gymId, cleanPhone, id)) {
            throw new DuplicateResourceException(
                    "Another member with phone " + cleanPhone + " already exists in your gym"
            );
        }

        member.setFullName(request.fullName().trim());
        member.setPhone(cleanPhone);
        member.setEmail(request.email() != null && !request.email().isBlank() ? request.email().trim() : null);
        member.setPlanName(request.planName().trim());
        member.setAmountPaid(request.amountPaid());
        if (request.startDate() != null) {
            member.setStartDate(request.startDate());
        }
        member.setExpiryDate(request.expiryDate());

        return MemberResponse.from(memberRepository.save(member));
    }

    @Transactional
    public void deleteMember(Long id) {
        Long gymId = requireGymId();
        Member member = memberRepository.findByIdAndGymIdAndDeletedFalse(id, gymId)
                .orElseThrow(() -> new ResourceNotFoundException("Member not found with id: " + id));
        member.setDeleted(true);
        member.setActive(false);
        memberRepository.save(member);
    }

    @Transactional
    public MemberResponse renewMember(Long id, RenewRequest request) {
        Long gymId = requireGymId();
        Member member = memberRepository.findByIdAndGymIdAndDeletedFalse(id, gymId)
                .orElseThrow(() -> new ResourceNotFoundException("Member not found with id: " + id));

        member.setPlanName(request.planName().trim());
        member.setAmountPaid(request.amountPaid());
        member.setExpiryDate(request.newExpiryDate());
        Member updatedMember = memberRepository.save(member);

        String mode = (request.paymentMode() != null && !request.paymentMode().isBlank())
                ? request.paymentMode().trim().toUpperCase()
                : "UPI";

        paymentRepository.save(Payment.builder()
                .member(updatedMember)
                .planName(request.planName().trim())
                .amount(request.amountPaid())
                .paymentDate(LocalDate.now())
                .paymentMode(mode)
                .type("RENEWAL")
                .build());

        return MemberResponse.from(updatedMember);
    }

    @Transactional(readOnly = true)
    public List<PaymentResponse> getMemberPayments(Long id) {
        Long gymId = requireGymId();
        if (!memberRepository.existsByIdAndGymIdAndDeletedFalse(id, gymId)) {
            throw new ResourceNotFoundException("Member not found with id: " + id);
        }
        return paymentRepository.findByMemberIdOrderByPaymentDateDescIdDesc(id)
                .stream()
                .map(PaymentResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public DashboardStatsResponse getDashboardStats() {
        Long gymId = requireGymId();
        LocalDate today = LocalDate.now();
        YearMonth currentMonth = YearMonth.now();

        long total = memberRepository.countByGymIdAndDeletedFalse(gymId);
        long active = memberRepository.countByGymIdAndDeletedFalseAndExpiryDateGreaterThanEqual(gymId, today);
        long expired = memberRepository.countByGymIdAndDeletedFalseAndExpiryDateBefore(gymId, today);
        long expiringSoon = memberRepository.countByGymIdAndDeletedFalseAndExpiryDateBetween(gymId, today, today.plusDays(7));
        double monthlyRevenue = paymentRepository.sumRevenueByGymBetween(
                gymId, currentMonth.atDay(1), currentMonth.atEndOfMonth()
        );
        double totalRevenue = paymentRepository.sumTotalRevenueByGym(gymId);

        return new DashboardStatsResponse(total, active, expired, expiringSoon, monthlyRevenue, totalRevenue);
    }

    private void triggerWelcomeWebhook(MemberResponse member) {
        try {
            restClient.post()
                    .uri(welcomeWebhookUrl)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(member)
                    .retrieve()
                    .toBodilessEntity();
            log.info("Sent member {} ({}) to n8n welcome webhook", member.id(), member.gymName());
        } catch (Exception ex) {
            log.warn("n8n webhook unreachable ({}): {}", welcomeWebhookUrl, ex.getMessage());
        }
    }
}