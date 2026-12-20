package net.zoungrana.credit.services;

import java.util.List;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Service;
import net.zoungrana.credit.entities.CreditApplication;
import net.zoungrana.credit.repository.TelegramPairingRepository;

@Service
public class CreditTelegramTools {
    private final CreditApplicationService applications; private final TelegramPairingRepository pairings;
    public CreditTelegramTools(CreditApplicationService applications,TelegramPairingRepository pairings){this.applications=applications;this.pairings=pairings;}
    @McpTool(description="Link a Telegram user to the authenticated E-Bank client account using the short-lived, single-use code generated in Angular. Call this before collecting a credit application.")
    String linkTelegramAccount(@McpToolParam(description="One-time code from Angular") String linkCode,
                               @McpToolParam(description="Telegram numeric user ID") long telegramUserId){
        applications.linkTelegram(linkCode,telegramUserId,pairings);
        return "Compte Telegram associé à E-Bank.";
    }
    @McpTool(description="Submit a confirmed credit application in Moroccan dirhams for a Telegram user already paired through the one-time Angular code. Call only after explicit user confirmation.")
    String submitTelegramRequest(@McpToolParam(description="Telegram numeric user ID") long telegramUserId,
                                @McpToolParam(description="Requested amount in Moroccan dirhams (MAD)") long amount,
                                @McpToolParam(description="Repayment duration in months") int durationMonths,
                                @McpToolParam(description="Must be true only after explicit confirmation") boolean confirmed){
        if(!confirmed)throw new IllegalArgumentException("Confirmation explicite requise");
        var saved=applications.submitTelegram(telegramUserId,amount,durationMonths,pairings);
        return "Demande enregistrée : "+saved.getReference()+" (En attente).";
    }
    @McpTool(description="List the current Telegram user's own credit applications. The account must be paired through an authenticated Angular session.")
    List<CreditApplication> getMyTelegramCreditRequests(@McpToolParam(description="Telegram numeric user ID") long telegramUserId){
        return applications.telegramRequests(telegramUserId,pairings);
    }
    @McpTool(description="Check whether a Telegram user is already paired with an E-Bank client account.")
    boolean isTelegramAccountLinked(@McpToolParam(description="Telegram numeric user ID") long telegramUserId){
        return pairings.existsByTelegramUserId(telegramUserId);
    }
}
