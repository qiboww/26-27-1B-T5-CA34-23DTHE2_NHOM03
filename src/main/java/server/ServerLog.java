package server;

import common.TransferUtils.Stats;

/** ServerLogger có thể bổ sung thời gian, luồng, ghi log ra file và console. */
@FunctionalInterface
public interface ServerLog {
    // stats là null nếu chưa có lượt truyền hoàn chỉnh.
    void record(String peer, String action, String result, Stats stats);
}
