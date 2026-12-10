package com.ironflow.api.controller;

import com.ironflow.api.dto.*;
import com.ironflow.api.service.MemberService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/members")
@RequiredArgsConstructor
public class MemberController {

    private final MemberService memberService;

    @GetMapping
    public ResponseEntity<List<MemberResponse>> getAllMembers() {
        return ResponseEntity.ok(memberService.getAllMembers());
    }

    @GetMapping("/expiring")
    public ResponseEntity<List<MemberResponse>> getExpiringMembers(
            @RequestParam(defaultValue = "3") int days) {
        return ResponseEntity.ok(memberService.getExpiringMembers(days));
    }

    @PostMapping
    public ResponseEntity<MemberResponse> addMember(@Valid @RequestBody MemberRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(memberService.createMember(request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<MemberResponse> updateMember(
            @PathVariable Long id,
            @Valid @RequestBody MemberRequest request) {
        return ResponseEntity.ok(memberService.updateMember(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteMember(@PathVariable Long id) {
        memberService.deleteMember(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/renew")
    public ResponseEntity<MemberResponse> renewMember(
            @PathVariable Long id,
            @Valid @RequestBody RenewRequest request) {
        return ResponseEntity.ok(memberService.renewMember(id, request));
    }

    @GetMapping("/{id}/payments")
    public ResponseEntity<List<PaymentResponse>> getMemberPayments(@PathVariable Long id) {
        return ResponseEntity.ok(memberService.getMemberPayments(id));
    }
}
