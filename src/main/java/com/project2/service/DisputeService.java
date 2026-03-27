package com.project2.service;

import com.project2.model.*;
import com.project2.repository.DisputeRepository;
import com.project2.repository.ProjectRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;

@Service
public class DisputeService {

    private final DisputeRepository disputeRepository;
    private final UserService userService;
    private final ProjectRepository projectRepository;
    private final NotificationService notificationService;

    public DisputeService(DisputeRepository disputeRepository, UserService userService,
            ProjectRepository projectRepository, NotificationService notificationService) {
        this.disputeRepository = disputeRepository;
        this.userService = userService;
        this.projectRepository = projectRepository;
        this.notificationService = notificationService;
    }

    @Transactional
    public void resolveDispute(Long disputeId, String decision, User admin) {
        Dispute dispute = disputeRepository.findById(disputeId)
                .orElseThrow(() -> new RuntimeException("Dispute not found"));

        Project project = dispute.getProject();
        BigDecimal amount = dispute.getAmount();
        User client = dispute.getClient();
        User freelancer = dispute.getFreelancer();

        if ("REFUND_CLIENT".equalsIgnoreCase(decision)) {
            userService.addToWallet(client, amount, "Refund for project: " + project.getTitle());
            dispute.setAdminDecision("Refunded to Client");
        } else if ("RELEASE_FREELANCER".equalsIgnoreCase(decision)) {
            userService.addToWallet(freelancer, amount, "Payment released for project: " + project.getTitle());
            dispute.setAdminDecision("Released to Freelancer");
        } else if ("SPLIT_50_50".equalsIgnoreCase(decision)) {
            BigDecimal half = amount.divide(new BigDecimal("2"), 2, BigDecimal.ROUND_HALF_UP);
            userService.addToWallet(client, half, "Partial refund (50%) for project: " + project.getTitle());
            userService.addToWallet(freelancer, half, "Partial payment (50%) for project: " + project.getTitle());
            dispute.setAdminDecision("Split 50/50 between Client and Freelancer");
        }

        dispute.setStatus("RESOLVED");
        disputeRepository.save(dispute);

        // Notify parties
        notificationService.send(client, "Dispute Resolved", "Admin decision: " + dispute.getAdminDecision(), "DISPUTE", "/client/reports");
        notificationService.send(freelancer, "Dispute Resolved", "Admin decision: " + dispute.getAdminDecision(), "DISPUTE", "/freelancer/notifications");
    }

    @Transactional
    public Dispute createDispute(Project project, User client, User freelancer, Report report, BigDecimal amount) {
        Dispute dispute = new Dispute();
        dispute.setProject(project);
        dispute.setClient(client);
        dispute.setFreelancer(freelancer);
        dispute.setReport(report);
        dispute.setAmount(amount);
        dispute.setStatus("PENDING");
        return disputeRepository.save(dispute);
    }
}
