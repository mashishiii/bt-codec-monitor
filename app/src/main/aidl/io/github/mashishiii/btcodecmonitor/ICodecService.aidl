package io.github.mashishiii.btcodecmonitor;

// Shizuku の UserService（shell 権限のプロセス）で動くコーデック読み取り
interface ICodecService {
    // Shizuku がサービスを止めるときに呼ぶ予約番号
    void destroy() = 16777114;

    // 接続中の A2DP 機器とコーデックを JSON で返す
    String readDevices() = 1;
}
