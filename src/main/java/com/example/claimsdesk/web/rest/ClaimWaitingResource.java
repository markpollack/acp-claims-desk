package com.example.claimsdesk.web.rest;

import com.example.claimsdesk.core.conversation.WaitingList;
import com.example.claimsdesk.core.conversation.WaitingList.Waiting;
import com.example.claimsdesk.security.Actors;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** {@code GET /api/claims/waiting}: what is waiting for the caller, for the home page ({@link WaitingList}). */
@RestController
public class ClaimWaitingResource {

    private final WaitingList waitingList;

    public ClaimWaitingResource(WaitingList waitingList) {
        this.waitingList = waitingList;
    }

    @GetMapping("/api/claims/waiting")
    public List<Waiting> waiting(Authentication authentication) {
        return waitingList.waiting(Actors.of(authentication));
    }
}
