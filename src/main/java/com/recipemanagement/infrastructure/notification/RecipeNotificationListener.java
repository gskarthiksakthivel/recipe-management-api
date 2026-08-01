package com.recipemanagement.infrastructure.notification;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * Asynchronous listener for {@link RecipeEvent}s.
 *
 * <p>Runs on a separate thread (Spring's async executor) so notification
 * dispatch never blocks the HTTP response.  A failure here does not roll
 * back the originating transaction — notifications are fire-and-forget.
 *
 * <p><strong>Production swap:</strong> Replace the log statement with a call
 * to Azure Service Bus (or Azure Communication Services) to send real e-mails.
 * The interface does not change — only this method body needs updating.
 */
@Slf4j
@Component
public class RecipeNotificationListener {

    @Async
    @EventListener
    public void onRecipeEvent(RecipeEvent event) {
        log.info("[NOTIFICATION] Recipe '{}' [id={}] was {}. Notifying {} recipient(s): {}",
                event.getRecipeName(),
                event.getRecipeId(),
                event.getType(),
                event.getRecipientEmails().size(),
                event.getRecipientEmails());

        /*
         * Azure production integration point:
         *
         *   serviceBusTemplate.sendAndAwait("recipe-notifications", event);
         *
         * A downstream Azure Function (or separate microservice) subscribes to
         * the Service Bus topic and calls Azure Communication Services to send
         * the actual e-mails to each recipient.
         */
    }
}
