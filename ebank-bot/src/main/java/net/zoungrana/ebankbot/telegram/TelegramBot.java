package net.zoungrana.ebankbot.telegram;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import net.zoungrana.ebankbot.agents.EBankAIAgent;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.content.Media;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Component;
import org.springframework.util.MimeTypeUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.TelegramBotsApi;
import org.telegram.telegrambots.meta.api.methods.ActionType;
import org.telegram.telegrambots.meta.api.methods.GetFile;
import org.telegram.telegrambots.meta.api.methods.send.SendChatAction;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.File;
import org.telegram.telegrambots.meta.api.objects.PhotoSize;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.updatesreceivers.DefaultBotSession;

import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import com.fasterxml.jackson.databind.ObjectMapper;

@Component
@RequiredArgsConstructor
public class TelegramBot extends TelegramLongPollingBot {
    private static final Logger logger = LoggerFactory.getLogger(TelegramBot.class);
    @Value("${telegram.token}")
    private String telegramBotToken;
    private final EBankAIAgent aiAgent;
    private final ToolCallbackProvider toolCallbacks;
    private final ObjectMapper objectMapper;
    private final Map<Long, CreditSession> creditSessions = new ConcurrentHashMap<>();
    private static class CreditSession { String code; Long amount; Integer months; int step; }

    @PostConstruct
    public void registerTelegramBot(){
        try {
            TelegramBotsApi api = new TelegramBotsApi(DefaultBotSession.class);
            api.registerBot(this);
        } catch (TelegramApiException e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public void onUpdateReceived(Update telegraRequest) {
        Long chatId = telegraRequest.hasMessage() ? telegraRequest.getMessage().getChatId() : null;
        try {
            if(!telegraRequest.hasMessage()) return;
            String messageText = telegraRequest.getMessage().getText();
            Long telegramUserId = telegraRequest.getMessage().getFrom().getId();
            if (messageText != null && handleCreditFlow(chatId, telegramUserId, messageText.trim())) return;
            List<PhotoSize> photos = telegraRequest.getMessage().getPhoto();
            List<Media> mediaList = new ArrayList<>();
            String caption =null;
            if (photos!=null){
                caption = telegraRequest.getMessage().getCaption();
                if (caption==null) caption="What do you see in this image";

                for (PhotoSize ps : photos){
                    String fileId = ps.getFileId();
                    GetFile getFile = new GetFile();
                    getFile.setFileId(fileId);
                    File file = execute(getFile);
                    String filePath = file.getFilePath();
                    String textUrl = "https://api.telegram.org/file/bot"
                            +getBotToken()+"/"+filePath;
                    URL fileUrl = new URL(textUrl);
                    mediaList.add(Media.builder()
                            .id(fileId)
                            .mimeType(MimeTypeUtils.IMAGE_PNG)
                            .data(new UrlResource(fileUrl))
                            .build());
                }
            }
            String query = messageText!=null?messageText:caption;
            UserMessage userMessage = UserMessage.builder()
                    .text(query)
                    .media(mediaList)
                    .build();
            sendTypingQuestion(chatId);
            String answer = aiAgent.chat(new Prompt(userMessage),chatId.toString());
            sendTextMessage(chatId, answer);
        } catch (Exception e) {
            logger.error("Impossible de traiter la mise à jour Telegram", e);
            if (chatId != null) {
                try {
                    sendTextMessage(chatId, "Je n'ai pas pu traiter votre message. Réessayez dans quelques instants.");
                } catch (TelegramApiException sendError) {
                    logger.error("Impossible d'envoyer le message d'erreur Telegram", sendError);
                }
            }
        }
    }

    private boolean handleCreditFlow(Long chatId, Long telegramUserId, String text) throws Exception {
        String lower=text.toLowerCase(Locale.ROOT);
        if(lower.startsWith("/credit-status")){
            sendTextMessage(chatId,callCreditTool("getMyTelegramCreditRequests", Map.of("telegramUserId",telegramUserId)));
            return true;
        }
        CreditSession session=creditSessions.get(telegramUserId);
        if(lower.equals("/credit") || lower.startsWith("/credit ")){
            session=new CreditSession();session.step=0;creditSessions.put(telegramUserId,session);
            String code=text.length()>7?text.substring(7).trim():"";
            if(!code.isBlank()){pairTelegram(chatId,telegramUserId,session,code);}
            else sendTextMessage(chatId,"Envoyez le code à usage unique affiché dans votre espace Angular.");
            return true;
        }
        if(lower.equals("/cancel")){creditSessions.remove(telegramUserId);sendTextMessage(chatId,"Parcours annulé. Aucune demande n'a été créée.");return true;}
        if(session==null)return false;
        if(session.step==0){pairTelegram(chatId,telegramUserId,session,text.trim());return true;}
        if(session.step==1){try{session.amount=Long.parseLong(text.replaceAll("[ €\\s]", ""));if(session.amount<100)throw new NumberFormatException();}catch(NumberFormatException ex){sendTextMessage(chatId,"Indiquez un montant entier valide d'au moins 100 €.");return true;}session.step=2;sendTextMessage(chatId,"Sur combien de mois souhaitez-vous rembourser ?");return true;}
        if(session.step==2){try{session.months=Integer.parseInt(text.replaceAll("\\D", ""));if(session.months<1||session.months>360)throw new NumberFormatException();}catch(NumberFormatException ex){sendTextMessage(chatId,"Indiquez une durée de 1 à 360 mois.");return true;}session.step=3;sendTextMessage(chatId,"Récapitulatif : "+session.amount+" €, sur "+session.months+" mois. Répondez OUI pour confirmer ou NON pour annuler.");return true;}
        if(session.step==3){creditSessions.remove(telegramUserId);if(!lower.equals("oui")&&!lower.equals("yes")){sendTextMessage(chatId,"Demande annulée. Aucune demande n'a été créée.");return true;}String result=callCreditTool("submitTelegramRequest",Map.of("telegramUserId",telegramUserId,"amount",session.amount,"durationMonths",session.months,"confirmed",true));sendTextMessage(chatId,result);return true;}
        return false;
    }

    private void pairTelegram(Long chatId,Long telegramUserId,CreditSession session,String code) throws Exception {
        try{String result=callCreditTool("linkTelegramAccount",Map.of("linkCode",code,"telegramUserId",telegramUserId));session.code=code;session.step=1;sendTextMessage(chatId,result+" Quel montant souhaitez-vous emprunter (en euros) ?");}
        catch(Exception e){creditSessions.remove(telegramUserId);sendTextMessage(chatId,"Code invalide ou expiré. Générez un nouveau code dans Angular, puis recommencez avec /credit.");}
    }

    private String callCreditTool(String suffix, Map<String,Object> arguments) throws Exception {
        for(ToolCallback callback:toolCallbacks.getToolCallbacks()){
            if(callback.getToolDefinition().name().endsWith(suffix)) return callback.call(objectMapper.writeValueAsString(arguments));
        }
        throw new IllegalStateException("Outil MCP crédit indisponible: "+suffix);
    }

    @Override
    public String getBotUsername() {
        return "EBank79Bot";
    }

    @Override
    public String getBotToken() {
        return telegramBotToken;
    }

    private void sendTextMessage(long chatId, String text) throws TelegramApiException {
        SendMessage sendMessage = new SendMessage(String.valueOf(chatId), text);
        execute(sendMessage);
    }

    private void sendTypingQuestion(long chatId) throws TelegramApiException {
        SendChatAction sendChatAction = new SendChatAction();
        sendChatAction.setChatId(String.valueOf(chatId));
        sendChatAction.setAction(ActionType.TYPING);
        execute(sendChatAction);
    }
}
