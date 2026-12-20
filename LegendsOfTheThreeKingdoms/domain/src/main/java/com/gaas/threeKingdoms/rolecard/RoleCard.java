package com.gaas.threeKingdoms.rolecard;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;


@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class RoleCard {

    private Role role;

    public static final int MIN_PLAYERS = 4;
    public static final int MAX_PLAYERS = 8;

    /** 標準版身分配置：4 主忠反內、5 主忠反反內、6 主忠反反反內、7 主忠忠反反反內、8 主忠忠反反反反內。 */
    public static final Map<Integer, RoleCard[]> ROLES = new HashMap<>() {{
        put(4, fromRoles(Role.MONARCH, Role.MINISTER, Role.REBEL, Role.TRAITOR));
        put(5, fromRoles(Role.MONARCH, Role.MINISTER, Role.REBEL, Role.TRAITOR, Role.REBEL));
        put(6, fromRoles(Role.MONARCH, Role.MINISTER, Role.REBEL, Role.REBEL, Role.REBEL, Role.TRAITOR));
        put(7, fromRoles(Role.MONARCH, Role.MINISTER, Role.MINISTER, Role.REBEL, Role.REBEL, Role.REBEL, Role.TRAITOR));
        put(8, fromRoles(Role.MONARCH, Role.MINISTER, Role.MINISTER, Role.REBEL, Role.REBEL, Role.REBEL, Role.REBEL, Role.TRAITOR));
    }};

    /** 取得 n 人局的身分牌；不支援的人數（&lt;4 或 &gt;8）直接拒絕，避免 ROLES.get 回 null 造成 NPE。 */
    public static RoleCard[] rolesFor(int playerCount) {
        RoleCard[] roles = ROLES.get(playerCount);
        if (roles == null) {
            throw new IllegalArgumentException(String.format(
                    "不支援 %d 人局，玩家人數必須介於 %d 到 %d 人之間", playerCount, MIN_PLAYERS, MAX_PLAYERS));
        }
        return roles;
    }


    public static RoleCard[] fromRoles(Role ... roles) {
        return Arrays.stream(roles).map(r -> new RoleCard(r)).collect(Collectors.toList()).toArray(new RoleCard[0]);
    }

}
