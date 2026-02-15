package pro.sky.telegrambot.service;

import com.pengrad.telegrambot.TelegramBot;
import com.pengrad.telegrambot.request.SendMessage;
import com.pengrad.telegrambot.response.SendResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pro.sky.telegrambot.model.NotificationTask;
import pro.sky.telegrambot.repository.NotificationTaskRepository;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
public class NotificationService {

    private Logger logger = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationTaskRepository notificationTaskRepository;
    private final TelegramBot telegramBot;

    @Autowired
    public NotificationService(NotificationTaskRepository notificationTaskRepository,
                               TelegramBot telegramBot) {
        this.notificationTaskRepository = notificationTaskRepository;
        this.telegramBot = telegramBot;
    }

    @Scheduled(cron = "0 0/1 * * * *")
    @Transactional
    public void sendScheduledNotifications() {
        LocalDateTime currentMinute = LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES);

        logger.info("Проверка уведомлений на время: {}", currentMinute);

        List<NotificationTask> tasksToSend = notificationTaskRepository
                .findByNotificationDateTimeAndIsSentFalse(currentMinute);

        if (tasksToSend.isEmpty()) {
            logger.debug("Нет уведомлений для отправки в {}", currentMinute);
            return;
        }

        logger.info("Найдено {} уведомлений для отправки в {}", tasksToSend.size(), currentMinute);

        for (NotificationTask task : tasksToSend) {
            sendNotificationWithRetry(task);
        }
    }

    private void sendNotificationWithRetry(NotificationTask task) {
        try {
            String messageText = String.format(
                    "🔔 НАПОМИНАНИЕ!\n\n" +
                            "📝 %s\n\n" +
                            "⏰ Запланировано на: %s",
                    task.getMessage(),
                    task.getNotificationDateTime().format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm"))
            );

            SendMessage sendMessage = new SendMessage(task.getChatId(), messageText);
            SendResponse response = telegramBot.execute(sendMessage);

            if (response.isOk()) {
                task.setIsSent(true);
                notificationTaskRepository.save(task);
                logger.info("✅ Уведомление успешно отправлено в чат {}: {}",
                        task.getChatId(), task.getMessage());
            } else {
                logger.error("❌ Ошибка при отправке уведомления в чат {}: {}",
                        task.getChatId(), response.description());
            }

        } catch (Exception e) {
            logger.error("❌ Исключение при отправке уведомления в чат {}: {}",
                    task.getChatId(), e.getMessage());
        }
    }

    @Scheduled(cron = "0 0/1 * * * *")
    @Transactional
    public void sendNotificationsInRange() {
        LocalDateTime now = LocalDateTime.now();

        LocalDateTime startOfCurrentMinute = now.truncatedTo(ChronoUnit.MINUTES);
        LocalDateTime startOfNextMinute = startOfCurrentMinute.plusMinutes(1);

        logger.info("Проверка уведомлений между {} и {}", startOfCurrentMinute, startOfNextMinute);

        List<NotificationTask> tasksToSend = notificationTaskRepository
                .findTasksInMinuteRange(startOfCurrentMinute, startOfNextMinute);

        for (NotificationTask task : tasksToSend) {
            sendNotificationWithRetry(task);
        }
    }
}