package pro.sky.telegrambot.repository;

import pro.sky.telegrambot.model.NotificationTask;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface NotificationTaskRepository extends JpaRepository<NotificationTask, Long> {

    List<NotificationTask> findByNotificationDateTimeAndIsSentFalse(LocalDateTime notificationDateTime);

    List<NotificationTask> findByNotificationDateTimeLessThanEqualAndIsSentFalse(LocalDateTime dateTime);

    List<NotificationTask> findByChatId(Long chatId);

    List<NotificationTask> findByChatIdAndIsSentFalse(Long chatId);

    List<NotificationTask> findByNotificationDateTime(LocalDateTime notificationDateTime);

    @Query("SELECT n FROM NotificationTask n WHERE DATE(n.notificationDateTime) = DATE(:date)")
    List<NotificationTask> findByNotificationDate(@Param("date") LocalDateTime date);

    @Query("SELECT n FROM NotificationTask n WHERE n.notificationDateTime >= :start AND n.notificationDateTime < :end AND n.isSent = false")
    List<NotificationTask> findTasksInMinuteRange(@Param("start") LocalDateTime start,
                                                  @Param("end") LocalDateTime end);
}