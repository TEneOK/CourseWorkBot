package pro.sky.telegrambot.listener;

import com.pengrad.telegrambot.TelegramBot;
import com.pengrad.telegrambot.UpdatesListener;
import com.pengrad.telegrambot.model.Update;
import com.pengrad.telegrambot.request.SendMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import pro.sky.telegrambot.model.NotificationTask;
import pro.sky.telegrambot.repository.NotificationTaskRepository;

import javax.annotation.PostConstruct;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class TelegramBotUpdatesListener implements UpdatesListener {

    private Logger logger = LoggerFactory.getLogger(TelegramBotUpdatesListener.class);

    @Autowired
    private TelegramBot telegramBot;

    @Autowired
    private NotificationTaskRepository notificationTaskRepository;

    private static final Pattern NOTIFICATION_PATTERN =
            Pattern.compile("(\\d{2}\\.\\d{2}\\.\\d{4}\\s\\d{2}:\\d{2})(\\s+)(.+)");

    private static final DateTimeFormatter DATE_TIME_FORMATTER =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    @PostConstruct
    public void init() {
        telegramBot.setUpdatesListener(this);
    }

    @Override
    public int process(List<Update> updates) {
        updates.forEach(update -> {
            logger.info("Processing update: {}", update);

            if (update.message() != null && update.message().text() != null) {
                String messageText = update.message().text();
                Long chatId = update.message().chat().id();

                if (messageText.equals("/start")) {
                    sendWelcomeMessage(chatId);
                }
                else {
                    processNotificationMessage(chatId, messageText);
                }
            }
        });

        return UpdatesListener.CONFIRMED_UPDATES_ALL;
    }

    private void sendWelcomeMessage(Long chatId) {
        SendMessage sendMessageRequest = new SendMessage(chatId,
                "Приветствую! Я бот для создания напоминаний.\n\n" +
                        "Для создания напоминания отправьте сообщение в формате:\n" +
                        "ДД.ММ.ГГГГ ЧЧ:ММ Текст напоминания\n\n" +
                        "Пример:\n" +
                        "01.01.2024 20:00 Сделать домашнюю работу"
        );
        telegramBot.execute(sendMessageRequest);
        logger.info("Welcome message sent to chat ID: {}", chatId);
    }

    private void processNotificationMessage(Long chatId, String messageText) {
        Matcher matcher = NOTIFICATION_PATTERN.matcher(messageText);

        if (matcher.matches()) {
            try {
                String dateTimeString = matcher.group(1);
                String notificationText = matcher.group(3);

                LocalDateTime notificationDateTime = LocalDateTime.parse(dateTimeString, DATE_TIME_FORMATTER);

                if (notificationDateTime.isBefore(LocalDateTime.now())) {
                    sendMessage(chatId, "❌ Нельзя создать напоминание на прошедшую дату!");
                    return;
                }

                // Создаем задачу
                NotificationTask task = new NotificationTask();
                task.setChatId(chatId);
                task.setMessage(notificationText);
                task.setNotificationDateTime(notificationDateTime);
                task.setIsSent(false);

                notificationTaskRepository.save(task);

                String successMessage = String.format(
                        "✅ Напоминание успешно создано!\n\n" +
                                "📅 Дата и время: %s\n" +
                                "📝 Текст: %s\n\n" +
                                "Я напомню вам об этом в указанное время.",
                        dateTimeString, notificationText
                );
                sendMessage(chatId, successMessage);

                logger.info("Notification task created for chat {}: {}", chatId, notificationDateTime);

            } catch (DateTimeParseException e) {
                sendMessage(chatId, "❌ Неверный формат даты и времени. Используйте формат: ДД.ММ.ГГГГ ЧЧ:ММ");
                logger.error("Failed to parse date time: {}", e.getMessage());
            } catch (Exception e) {
                sendMessage(chatId, "❌ Произошла ошибка при создании напоминания. Попробуйте позже.");
                logger.error("Error saving notification task", e);
            }
        } else {
            sendMessage(chatId,
                    "❌ Неверный формат сообщения.\n\n" +
                            "Для создания напоминания используйте формат:\n" +
                            "ДД.ММ.ГГГГ ЧЧ:ММ Текст напоминания\n\n" +
                            "Пример:\n" +
                            "01.01.2024 20:00 Сделать домашнюю работу"
            );
        }
    }

    private void sendMessage(Long chatId, String text) {
        SendMessage message = new SendMessage(chatId, text);
        telegramBot.execute(message);
    }
}