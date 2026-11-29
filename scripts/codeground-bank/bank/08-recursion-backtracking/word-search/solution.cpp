static int R, C;
static vector<string> B;
static string W;

static bool dfs(int r, int c, int i) {
    if (r < 0 || c < 0 || r >= R || c >= C || B[r][c] != W[i]) return false;
    if (i + 1 == (int)W.size()) return true;
    char keep = B[r][c];
    B[r][c] = 0;
    bool ok = dfs(r + 1, c, i + 1) || dfs(r - 1, c, i + 1) || dfs(r, c + 1, i + 1) || dfs(r, c - 1, i + 1);
    B[r][c] = keep;
    return ok;
}

bool solve(vector<string>& board, string word) {
    B = board; W = word;
    R = B.size(); C = B[0].size();
    int cnt[128] = {0};
    for (auto& row : B) for (char ch : row) cnt[(int)ch]++;
    int need[128] = {0};
    for (char ch : W) need[(int)ch]++;
    for (int i = 0; i < 128; i++) if (need[i] > cnt[i]) return false;
    if (cnt[(int)W.back()] < cnt[(int)W[0]]) reverse(W.begin(), W.end());
    for (int r = 0; r < R; r++)
        for (int c = 0; c < C; c++)
            if (dfs(r, c, 0)) return true;
    return false;
}
