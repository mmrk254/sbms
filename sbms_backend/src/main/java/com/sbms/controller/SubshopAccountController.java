package com.sbms.controller;

import com.sbms.dto.SubshopAccountLoginRequestDto;
import com.sbms.dto.SubshopAccountLoginResponseDto;
import com.sbms.dto.SubshopAccountRegisterRequestDto;
import com.sbms.dto.SubshopAccountViewDto;
import com.sbms.service.SubshopAccountService;
import com.sbms.service.JwtTokenService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.List;

@RestController
@RequestMapping("/api/subshops")
@CrossOrigin(origins = "*")
public class SubshopAccountController {

    private final SubshopAccountService service;
    private final JwtTokenService jwtTokenService;

    public SubshopAccountController(SubshopAccountService service, JwtTokenService jwtTokenService) {
        this.service = service;
        this.jwtTokenService = jwtTokenService;
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody SubshopAccountRegisterRequestDto request) {
        try {
            service.register(request);
            return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("success", true));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody SubshopAccountLoginRequestDto request) {
        try {
            SubshopAccountLoginResponseDto response = service.login(request);
            response.setAccessToken(jwtTokenService.issueSubshopToken(response.getBusinessId(), response.getEmployeeId()));
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Invalid email or password"));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/business/{businessId}")
    public ResponseEntity<?> listForBusiness(@PathVariable Long businessId) {
        try {
            List<SubshopAccountViewDto> data = service.listForBusiness(businessId);
            return ResponseEntity.ok(data);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("error", e.getMessage()));
        }
    }

    @DeleteMapping("/{accountId}")
    public ResponseEntity<?> delete(@PathVariable Long accountId, @RequestParam Long businessId) {
        try {
            service.deleteAccount(businessId, accountId);
            return ResponseEntity.ok(Map.of("success", true));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("error", e.getMessage()));
        }
    }
}

