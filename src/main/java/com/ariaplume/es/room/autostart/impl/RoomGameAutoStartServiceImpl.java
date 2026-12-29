package com.ariaplume.es.room.autostart.impl;

import com.ariaplume.es.game.engine.EngineInitializer;
import com.ariaplume.es.room.autostart.RoomGameAutoStartService;
import org.springframework.stereotype.Service;

@Service
public class RoomGameAutoStartServiceImpl implements RoomGameAutoStartService {
    private final EngineInitializer initializer;
    public RoomGameAutoStartServiceImpl(EngineInitializer initializer){this.initializer=initializer;}
    @Override public Long processExpiredRoom(Long room){return initializer.expiredRoom(room);}
}
