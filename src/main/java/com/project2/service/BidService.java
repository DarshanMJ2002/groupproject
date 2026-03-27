package com.project2.service;

import com.project2.model.Bid;
import com.project2.model.BidStatus;
import com.project2.model.Project;
import com.project2.model.User;
import com.project2.model.ProjectStatus;
import com.project2.repository.BidRepository;
import com.project2.repository.ProjectRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class BidService {

    private final BidRepository bidRepository;
    private final ProjectRepository projectRepository;
    private final NotificationService notificationService;

    public BidService(BidRepository bidRepository, ProjectRepository projectRepository, NotificationService notificationService) {
        this.bidRepository = bidRepository;
        this.projectRepository = projectRepository;
        this.notificationService = notificationService;
    }

    @Transactional
    public Bid submitBid(Bid bid) {
        if (bidRepository.existsByProjectAndFreelancer(bid.getProject(), bid.getFreelancer())) {
            throw new RuntimeException("You have already submitted a bid for this project");
        }
        return bidRepository.save(bid);
    }

    @Transactional
    public void acceptBid(Long bidId) {
        Bid acceptedBid = bidRepository.findById(bidId)
                .orElseThrow(() -> new RuntimeException("Bid not found"));
        
        Project project = acceptedBid.getProject();
        User freelancer = acceptedBid.getFreelancer();

        // 1. Mark accepted bid
        acceptedBid.setStatus(BidStatus.ACCEPTED);
        bidRepository.save(acceptedBid);

        // 2. Assign freelancer to project and update status
        project.setAssignedFreelancer(freelancer);
        project.setStatus(ProjectStatus.IN_PROGRESS);
        projectRepository.save(project);

        // 3. Reject all other pending bids for this project
        List<Bid> otherBids = bidRepository.findByProject(project);
        for (Bid bid : otherBids) {
            if (!bid.getId().equals(bidId) && bid.getStatus() == BidStatus.PENDING) {
                bid.setStatus(BidStatus.REJECTED);
                bidRepository.save(bid);
                notificationService.send(bid.getFreelancer(), "Bid Rejected", 
                    "Your bid for project '" + project.getTitle() + "' was rejected.", "BID_REJECTED", "/freelancer/browse");
            }
        }

        // 4. Notify accepted freelancer
        notificationService.send(freelancer, "Bid Accepted! 🎉", 
            "The client accepted your bid for '" + project.getTitle() + "'. Start working now!", "BID_ACCEPTED", "/freelancer/dashboard");
    }

    @Transactional
    public void rejectBid(Long bidId) {
        Bid bid = bidRepository.findById(bidId)
                .orElseThrow(() -> new RuntimeException("Bid not found"));
        bid.setStatus(BidStatus.REJECTED);
        bidRepository.save(bid);
        notificationService.send(bid.getFreelancer(), "Bid Rejected", 
            "Your bid for project '" + bid.getProject().getTitle() + "' was rejected.", "BID_REJECTED", "/freelancer/browse");
    }

    public List<Bid> findByProject(Project project) {
        return bidRepository.findByProject(project);
    }

    public List<Bid> findByFreelancer(User freelancer) {
        return bidRepository.findByFreelancer(freelancer);
    }

    public List<Bid> searchBids(User freelancer, BidStatus status, String search) {
        return bidRepository.searchBids(freelancer, status, search);
    }

    public Optional<Bid> findById(Long id) {
        return bidRepository.findById(id);
    }

    @Transactional
    public void withdrawBid(Long bidId) {
        Bid bid = bidRepository.findById(bidId)
                .orElseThrow(() -> new RuntimeException("Bid not found"));
        bid.setStatus(BidStatus.WITHDRAWN);
        bidRepository.save(bid);
    }

    public long countBidsForProject(Project project) {
        return bidRepository.countByProject(project);
    }
}
