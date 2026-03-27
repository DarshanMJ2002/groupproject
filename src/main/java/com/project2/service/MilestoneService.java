package com.project2.service;

import com.project2.model.*;
import com.project2.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class MilestoneService {

    private final MilestoneRepository milestoneRepository;
    private final UserService userService;
    private final WalletTransactionRepository walletTransactionRepository;
    private final ProjectRepository projectRepository;
    private final NotificationService notificationService;

    public MilestoneService(MilestoneRepository milestoneRepository, UserService userService,
            WalletTransactionRepository walletTransactionRepository, ProjectRepository projectRepository,
            NotificationService notificationService) {
        this.milestoneRepository = milestoneRepository;
        this.userService = userService;
        this.walletTransactionRepository = walletTransactionRepository;
        this.projectRepository = projectRepository;
        this.notificationService = notificationService;
    }

    @Transactional
    public Milestone createMilestone(Milestone milestone) {
        long count = milestoneRepository.findByProjectOrderByOrderIndexAsc(milestone.getProject()).size();
        milestone.setOrderIndex((int) count + 1);
        return milestoneRepository.save(milestone);
    }

    public List<Milestone> findByProject(Project project) {
        return milestoneRepository.findByProjectOrderByOrderIndexAsc(project);
    }

    public Optional<Milestone> findById(Long id) {
        return milestoneRepository.findById(id);
    }

    @Transactional
    public void submitMilestone(Long milestoneId, String deliveryFilePath) {
        Milestone m = milestoneRepository.findById(milestoneId)
                .orElseThrow(() -> new RuntimeException("Milestone not found"));
        m.setStatus(MilestoneStatus.SUBMITTED);
        if (deliveryFilePath != null && !deliveryFilePath.trim().isEmpty()) {
            m.setDeliveryFilePath(deliveryFilePath);
        }
        milestoneRepository.save(m);
    }

    @Transactional
    public void approveMilestone(Long milestoneId) {
        Milestone m = milestoneRepository.findById(milestoneId)
                .orElseThrow(() -> new RuntimeException("Milestone not found"));
        m.setStatus(MilestoneStatus.APPROVED);
        milestoneRepository.save(m);

        // Release payment
        Project project = m.getProject();
        User freelancer = project.getAssignedFreelancer();
        User client = project.getClient();

        if (m.getAmount() != null && freelancer != null && client != null) {
            userService.deductFromWallet(client, m.getAmount(), "Payment for milestone: " + m.getTitle());
            java.math.BigDecimal commission = m.getAmount().multiply(new java.math.BigDecimal("0.05"));
            java.math.BigDecimal freelancerPayment = m.getAmount().subtract(commission);
            userService.addToWallet(freelancer, freelancerPayment, "Payment for milestone: " + m.getTitle());

            double currentScore = freelancer.getPerformanceScore() != null ? freelancer.getPerformanceScore() : 5.0;
            freelancer.setPerformanceScore(Math.min(10.0, currentScore + 0.1));
            userService.save(freelancer);
            
            notificationService.send(freelancer, "Milestone Approved! 💰", 
                "Your milestone '" + m.getTitle() + "' was approved and ₹" + freelancerPayment + " added to wallet.", "MILESTONE_APPROVED", "/freelancer/dashboard");
        }

        // Check if all milestones are approved to complete project
        List<Milestone> allMilestones = milestoneRepository.findByProjectOrderByOrderIndexAsc(project);
        boolean allApproved = allMilestones.stream().allMatch(ms -> ms.getStatus() == MilestoneStatus.APPROVED);
        if (allApproved && !allMilestones.isEmpty()) {
            project.setStatus(ProjectStatus.COMPLETED);
            projectRepository.save(project);
            notificationService.send(client, "Project Completed! ✅", "All milestones for '" + project.getTitle() + "' are finished.", "PROJECT_COMPLETED", "/client/dashboard");
            notificationService.send(freelancer, "Project Completed! ✅", "Great job! Project '" + project.getTitle() + "' is marked as completed.", "PROJECT_COMPLETED", "/freelancer/dashboard");
        }
    }

    @Transactional
    public void requestRevision(Long milestoneId, String feedback) {
        Milestone m = milestoneRepository.findById(milestoneId)
                .orElseThrow(() -> new RuntimeException("Milestone not found"));
        m.setStatus(MilestoneStatus.REVISION_REQUESTED);
        m.setClientFeedback(feedback);
        milestoneRepository.save(m);
        
        notificationService.send(m.getProject().getAssignedFreelancer(), "Revision Requested 🔄", 
            "The client requested a revision for '" + m.getTitle() + "': " + feedback, "MILESTONE_REVISION", "/freelancer/dashboard");
    }

    @Transactional
    public void rejectMilestone(Long milestoneId, String feedback) {
        requestRevision(milestoneId, feedback); // Alias for consistency with new requirements
    }

    @Transactional
    public Milestone save(Milestone milestone) {
        return milestoneRepository.save(milestone);
    }
}
