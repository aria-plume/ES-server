package com.ariaplume.es.room.autostart;

import com.ariaplume.es.room.mapper.RoomMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class RoomGameAutoStartScheduler {

    private static final Logger log = LoggerFactory.getLogger(RoomGameAutoStartScheduler.class);
    private static final int BATCH_SIZE = 50;

    private final RoomMapper roomMapper;
    private final RoomGameAutoStartService autoStartService;

    public RoomGameAutoStartScheduler(RoomMapper roomMapper,
                                      RoomGameAutoStartService autoStartService) {
        this.roomMapper = roomMapper;
        this.autoStartService = autoStartService;
    }

    @Scheduled(
            fixedDelayString = "${es.room.character-selection.scan-delay-ms:1000}",
            initialDelayString = "${es.room.character-selection.initial-delay-ms:1000}"
    )
    public void processExpiredRooms() {
        for (Long roomId : roomMapper.selectExpiredCharacterSelectingRoomIds(BATCH_SIZE)) {
            try {
                autoStartService.processExpiredRoom(roomId);
            } catch (Exception exception) {
                // 一个异常房间不能阻塞同一批次中的其他房间，保留过期状态供后续重试。
                log.error("自动开始房间失败，roomId={}", roomId, exception);
            }
        }
    }
}
