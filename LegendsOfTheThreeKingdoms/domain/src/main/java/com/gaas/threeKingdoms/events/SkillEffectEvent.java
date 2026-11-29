package com.gaas.threeKingdoms.events;

import com.gaas.threeKingdoms.player.Player;
import lombok.Getter;

import java.util.List;

/**
 * 通用「武將技發動結果」廣播事件。
 */
@Getter
public class SkillEffectEvent extends DomainEvent {

    private final String skillName;
    private final String playerId;
    private final boolean accepted;
    private final List<String> dataCardIds;
    private final String dataPlayerId;

    /** 預設訊息「技能：武將名 發動／放棄」。 */
    public SkillEffectEvent(String skillName, Player player, boolean accepted,
                            List<String> dataCardIds, String dataPlayerId) {
        this(skillName, player.getId(), accepted, dataCardIds, dataPlayerId,
                defaultMessage(skillName, player.getGeneralName(), accepted));
    }

    /**
     * 只有 playerId 時的舊版：訊息會寫成 id。請改用 {@link #SkillEffectEvent(String, Player, boolean, List, String)}
     * 或自帶 message 的版本；保留給尚未改寫的技能。
     */
    @Deprecated
    public SkillEffectEvent(String skillName, String playerId, boolean accepted,
                            List<String> dataCardIds, String dataPlayerId) {
        this(skillName, playerId, accepted, dataCardIds, dataPlayerId,
                defaultMessage(skillName, playerId, accepted));
    }

    private static String defaultMessage(String skillName, String who, boolean accepted) {
        return String.format("%s：%s %s", skillName, who, accepted ? "發動" : "放棄");
    }

    /** 帶具體結算訊息的版本（Player 版）。 */
    public SkillEffectEvent(String skillName, Player player, boolean accepted,
                            List<String> dataCardIds, String dataPlayerId, String message) {
        this(skillName, player.getId(), accepted, dataCardIds, dataPlayerId, message);
    }

    /** 帶具體結算訊息的版本 — 前端顯示事件層 message（issue #235）。 */
    public SkillEffectEvent(String skillName, String playerId, boolean accepted,
                            List<String> dataCardIds, String dataPlayerId, String message) {
        super("SkillEffectEvent", message);
        this.skillName = skillName;
        this.playerId = playerId;
        this.accepted = accepted;
        this.dataCardIds = dataCardIds;
        this.dataPlayerId = dataPlayerId;
    }
}
