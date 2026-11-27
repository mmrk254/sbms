package com.sbms.controller;

import com.sbms.entity.SubshopMessage;
import com.sbms.repository.SubshopMessageRepository;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/messages")
@CrossOrigin(origins = "*")
public class MessageController {

    private final SubshopMessageRepository messageRepository;
    private static final Path MEDIA_DIR = Paths.get("uploads", "messages");

    public MessageController(SubshopMessageRepository messageRepository) {
        this.messageRepository = messageRepository;
    }

    @GetMapping("/business/{businessId}")
    public ResponseEntity<List<SubshopMessage>> getBusinessMessages(@PathVariable Long businessId) {
        return ResponseEntity.ok(messageRepository.findByBusinessIdOrderByCreatedAtDesc(businessId));
    }

    @GetMapping("/business/{businessId}/employee/{employeeId}")
    public ResponseEntity<List<SubshopMessage>> getEmployeeMessages(@PathVariable Long businessId,
                                                                    @PathVariable Long employeeId) {
        return ResponseEntity.ok(messageRepository.findByBusinessIdAndEmployeeIdOrderByCreatedAtDesc(businessId, employeeId));
    }

    @GetMapping("/business/{businessId}/unread-count")
    public ResponseEntity<Map<String, Long>> getUnreadCount(@PathVariable Long businessId) {
        long count = messageRepository.findByBusinessIdOrderByCreatedAtDesc(businessId).stream()
                .filter(m -> !m.isReadByOwner())
                .filter(m -> !"OWNER".equalsIgnoreCase(m.getSenderRole()))
                .count();
        Map<String, Long> payload = new HashMap<>();
        payload.put("unreadCount", count);
        return ResponseEntity.ok(payload);
    }

    @GetMapping("/business/{businessId}/employee/{employeeId}/unread-count")
    public ResponseEntity<Map<String, Long>> getEmployeeUnreadCount(@PathVariable Long businessId,
                                                                     @PathVariable Long employeeId) {
        long count = messageRepository.findByBusinessIdAndEmployeeIdOrderByCreatedAtDesc(businessId, employeeId).stream()
                .filter(m -> !m.isReadByEmployee())
                .filter(m -> "OWNER".equalsIgnoreCase(m.getSenderRole()))
                .count();
        Map<String, Long> payload = new HashMap<>();
        payload.put("unreadCount", count);
        return ResponseEntity.ok(payload);
    }

    @PostMapping
    public ResponseEntity<?> sendMessage(@RequestBody SubshopMessage request, @AuthenticationPrincipal Jwt jwt) {
        Long businessId = claimAsLong(jwt, "businessId");
        Long actorId = claimAsLong(jwt, "actorId");
        String role = jwt.getClaimAsString("role");
        if (request.getBusinessId() == null || request.getEmployeeId() == null
                || request.getSenderName() == null || request.getMessageText() == null
                || request.getMessageText().trim().isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "businessId, employeeId, senderName and messageText are required"));
        }
        if (businessId == null || !businessId.equals(request.getBusinessId())
                || ("SUBSHOP".equals(role) && (actorId == null || !actorId.equals(request.getEmployeeId())))) {
            return ResponseEntity.status(403).body(Map.of("error", "Message is outside this session"));
        }
        request.setSenderRole(role);
        request.setId(null);
        normalizeAndSetReadFlags(request);
        SubshopMessage saved = messageRepository.save(request);
        return ResponseEntity.ok(saved);
    }

    @PostMapping("/upload")
    public ResponseEntity<?> uploadMessage(
            @RequestParam Long businessId,
            @RequestParam Long employeeId,
            @RequestParam String senderName,
            @RequestParam(required = false) String senderRole,
            @RequestParam(required = false) String messageType,
            @RequestParam(required = false) String messageText,
            @RequestParam MultipartFile file,
            @AuthenticationPrincipal Jwt jwt
    ) {
        Long tokenBusinessId = claimAsLong(jwt, "businessId");
        Long actorId = claimAsLong(jwt, "actorId");
        String role = jwt.getClaimAsString("role");
        if (tokenBusinessId == null || !tokenBusinessId.equals(businessId)
                || ("SUBSHOP".equals(role) && (actorId == null || !actorId.equals(employeeId)))) {
            return ResponseEntity.status(403).body(Map.of("error", "Message is outside this session"));
        }
        if (file == null || file.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "file is required"));
        }
        try {
            Files.createDirectories(MEDIA_DIR);
            String original = StringUtils.cleanPath(file.getOriginalFilename() != null ? file.getOriginalFilename() : "file.bin");
            String ext = "";
            int dot = original.lastIndexOf('.');
            if (dot >= 0) ext = original.substring(dot);
            String filename = UUID.randomUUID() + ext;
            Path target = MEDIA_DIR.resolve(filename);
            Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);

            SubshopMessage message = new SubshopMessage();
            message.setBusinessId(businessId);
            message.setEmployeeId(employeeId);
            message.setSenderName(senderName);
            message.setSenderRole(role);
            message.setMessageType(messageType);
            message.setMessageText(messageText == null ? "" : messageText.trim());
            message.setMediaUrl("/api/messages/media/" + filename);
            normalizeAndSetReadFlags(message);
            SubshopMessage saved = messageRepository.save(message);
            return ResponseEntity.ok(saved);
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("error", "Failed to upload file"));
        }
    }

    @GetMapping("/media/{filename:.+}")
    public ResponseEntity<Resource> getMedia(@PathVariable String filename) {
        String normalized = java.nio.file.Paths.get(filename).getFileName().toString();
        if (!normalized.equals(filename)) return ResponseEntity.badRequest().build();
        try {
            Path file = MEDIA_DIR.resolve(filename).normalize();
            Resource resource = new UrlResource(file.toUri());
            if (!resource.exists()) return ResponseEntity.notFound().build();
            String contentType = Files.probeContentType(file);
            if (contentType == null) contentType = "application/octet-stream";
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_TYPE, contentType)
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + normalized.replace("\"", "") + "\"")
                    .header("X-Content-Type-Options", "nosniff")
                    .body(resource);
        } catch (MalformedURLException e) {
            return ResponseEntity.badRequest().build();
        } catch (Exception e) {
            return ResponseEntity.internalServerError().build();
        }
    }

    @PutMapping("/{id}/read")
    public ResponseEntity<?> markRead(@PathVariable Long id) {
        return messageRepository.findById(id).map(msg -> {
            msg.setReadByOwner(true);
            messageRepository.save(msg);
            return ResponseEntity.ok(Map.of("status", "ok"));
        }).orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/business/{businessId}/read-all")
    public ResponseEntity<Map<String, String>> markAllRead(@PathVariable Long businessId) {
        List<SubshopMessage> messages = messageRepository.findByBusinessIdOrderByCreatedAtDesc(businessId);
        for (SubshopMessage m : messages) {
            if (!m.isReadByOwner() && !"OWNER".equalsIgnoreCase(m.getSenderRole())) {
                m.setReadByOwner(true);
                messageRepository.save(m);
            }
        }
        return ResponseEntity.ok(Map.of("status", "ok"));
    }

    @PutMapping("/business/{businessId}/employee/{employeeId}/read-all")
    public ResponseEntity<Map<String, String>> markEmployeeReadAll(@PathVariable Long businessId,
                                                                   @PathVariable Long employeeId,
                                                                   @AuthenticationPrincipal Jwt jwt) {
        Long tokenBusinessId = claimAsLong(jwt, "businessId");
        Long actorId = claimAsLong(jwt, "actorId");
        String role = jwt.getClaimAsString("role");
        if (!businessId.equals(tokenBusinessId)
                || ("SUBSHOP".equals(role) && !employeeId.equals(actorId))) {
            return ResponseEntity.status(403).body(Map.of("status", "forbidden"));
        }
        List<SubshopMessage> messages = messageRepository.findByBusinessIdAndEmployeeIdOrderByCreatedAtDesc(businessId, employeeId);
        for (SubshopMessage m : messages) {
            if (!m.isReadByEmployee() && "OWNER".equalsIgnoreCase(m.getSenderRole())) {
                m.setReadByEmployee(true);
                messageRepository.save(m);
            }
        }
        return ResponseEntity.ok(Map.of("status", "ok"));
    }

    private void normalizeAndSetReadFlags(SubshopMessage message) {
        String role = message.getSenderRole();
        if (role == null || role.isBlank()) {
            String sender = message.getSenderName() != null ? message.getSenderName() : "";
            role = sender.equalsIgnoreCase("Owner")
                    || sender.equalsIgnoreCase("Admin")
                    || sender.equalsIgnoreCase("Main Business")
                    ? "OWNER" : "SUBSHOP";
        }
        message.setSenderRole(role.toUpperCase());
        String type = message.getMessageType();
        if (type == null || type.isBlank()) type = "TEXT";
        message.setMessageType(type.toUpperCase());
        if ("OWNER".equalsIgnoreCase(message.getSenderRole())) {
            message.setReadByEmployee(false);
            message.setReadByOwner(true);
        } else {
            message.setReadByOwner(false);
            message.setReadByEmployee(true);
        }
    }

    private Long claimAsLong(Jwt jwt, String claim) {
        Object value = jwt.getClaims().get(claim);
        return value instanceof Number ? ((Number) value).longValue() : null;
    }
}
