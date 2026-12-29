package com.ariaplume.es.room.vo;

import com.ariaplume.es.common.localization.ChineseTextMapper;

import java.time.LocalDateTime;

public class RoomMemberVO {

    private Long userId;
    private String username;
    private String nickname;
    private String avatarUrl;
    private Integer seatNo;
    private String memberRole;
    private String readyStatus;
    private Long selectedCharacterId;
    private String selectedCharacterCode;
    private String selectedCharacterName;
    private String selectedCharacterTitle;
    private String selectedCharacterSkillName;
    private String selectedCharacterSkillText;
    private String selectedCharacterSkillEffectId;
    private LocalDateTime joinedAt;

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getNickname() {
        return nickname;
    }

    public void setNickname(String nickname) {
        this.nickname = nickname;
    }

    public String getAvatarUrl() {
        return avatarUrl;
    }

    public void setAvatarUrl(String avatarUrl) {
        this.avatarUrl = avatarUrl;
    }

    public Integer getSeatNo() {
        return seatNo;
    }

    public void setSeatNo(Integer seatNo) {
        this.seatNo = seatNo;
    }

    public String getMemberRole() {
        return memberRole;
    }

    public String getMemberRoleText() {
        return ChineseTextMapper.memberRoleText(memberRole);
    }

    public void setMemberRole(String memberRole) {
        this.memberRole = memberRole;
    }

    public String getReadyStatus() {
        return readyStatus;
    }

    public String getReadyStatusText() {
        return ChineseTextMapper.statusText(readyStatus);
    }

    public void setReadyStatus(String readyStatus) {
        this.readyStatus = readyStatus;
    }

    public Long getSelectedCharacterId() {
        return selectedCharacterId;
    }

    public void setSelectedCharacterId(Long selectedCharacterId) {
        this.selectedCharacterId = selectedCharacterId;
    }

    public String getSelectedCharacterCode() {
        return selectedCharacterCode;
    }

    public void setSelectedCharacterCode(String selectedCharacterCode) {
        this.selectedCharacterCode = selectedCharacterCode;
    }

    public String getSelectedCharacterName() {
        return selectedCharacterName;
    }

    public void setSelectedCharacterName(String selectedCharacterName) {
        this.selectedCharacterName = selectedCharacterName;
    }

    public String getSelectedCharacterTitle() {
        return selectedCharacterTitle;
    }

    public void setSelectedCharacterTitle(String selectedCharacterTitle) {
        this.selectedCharacterTitle = selectedCharacterTitle;
    }

    public String getSelectedCharacterSkillName() {
        return selectedCharacterSkillName;
    }

    public void setSelectedCharacterSkillName(String selectedCharacterSkillName) {
        this.selectedCharacterSkillName = selectedCharacterSkillName;
    }

    public String getSelectedCharacterSkillText() {
        return selectedCharacterSkillText;
    }

    public void setSelectedCharacterSkillText(String selectedCharacterSkillText) {
        this.selectedCharacterSkillText = selectedCharacterSkillText;
    }

    public String getSelectedCharacterSkillEffectId() {
        return selectedCharacterSkillEffectId;
    }

    public void setSelectedCharacterSkillEffectId(String selectedCharacterSkillEffectId) {
        this.selectedCharacterSkillEffectId = selectedCharacterSkillEffectId;
    }

    public LocalDateTime getJoinedAt() {
        return joinedAt;
    }

    public void setJoinedAt(LocalDateTime joinedAt) {
        this.joinedAt = joinedAt;
    }
}
