package com.chinaex123.transformation.client.render;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.JukeboxBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;

/**
 * 客户端唱片机播放状态追踪。
 * <p>
 * 通过监听原版唱片机的开始与停止 level event 维护一份正在播放的坐标集合，
 * 供形变招式等逻辑判断附近是否有唱片机在播放。
 * 查询时会顺带校正失效记录，区块未加载的坐标则暂时保留。
 */
public final class JukeboxPlaybackTracker {

    /** 当前认为正在播放的唱片机坐标。 */
    private static final Set<BlockPos> PLAYING = new HashSet<>();

    private JukeboxPlaybackTracker() {
    }

    /**
     * 处理原版唱片机 level event。
     *
     * @param type 事件 id，开始或停止播放歌曲
     * @param pos  唱片机坐标，开始时会转为不可变坐标再记录
     */
    public static void onLevelEvent(int type, BlockPos pos) {
        if (type == LevelEvent.SOUND_PLAY_JUKEBOX_SONG) {
            PLAYING.add(pos.immutable());
        } else if (type == LevelEvent.SOUND_STOP_JUKEBOX_SONG) {
            PLAYING.remove(pos);
        }
    }

    /**
     * 判断指定中心附近是否有正在播放的唱片机。
     * <p>
     * 遍历时顺带清理唱片已取出或方块被替换的记录，避免停止包丢失导致一直判定为播放；
     * 区块未加载（方块为空气）的坐标先保留，等加载回来再判断。
     *
     * @param level  客户端世界
     * @param center 中心坐标
     * @param range  半径
     * @return 附近有正在播放的唱片机返回 true，否则返回 false
     */
    public static boolean isPlayingNearby(ClientLevel level, Vec3 center, double range) {
        Iterator<BlockPos> iterator = PLAYING.iterator();
        while (iterator.hasNext()) {
            BlockPos pos = iterator.next();
            var state = level.getBlockState(pos);
            if (state.isAir()) {
                // 区块没加载，先保留记录，等加载回来再判断
                continue;
            }
            // 唱片已取出或方块被换掉时清掉旧记录，避免停止包丢失导致一直跳
            if (!(state.getBlock() instanceof JukeboxBlock) || !state.getValue(JukeboxBlock.HAS_RECORD)) {
                iterator.remove();
                continue;
            }
            if (pos.closerToCenterThan(center, range)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 清空所有播放记录。
     * <p>
     * 切换世界或退出时调用，避免旧世界的坐标残留。
     */
    public static void clear() {
        PLAYING.clear();
    }
}
