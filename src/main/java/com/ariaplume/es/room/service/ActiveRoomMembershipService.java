package com.ariaplume.es.room.service;

import com.ariaplume.es.room.vo.ActiveRoomMembershipVO;

public interface ActiveRoomMembershipService {

    ActiveRoomMembershipVO findUniqueActiveMembership(Long userId);
}
