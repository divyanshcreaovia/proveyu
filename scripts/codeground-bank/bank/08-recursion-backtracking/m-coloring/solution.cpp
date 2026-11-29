static int N, M;
static vector<int> nb[10];
static int color[10];

static bool place(int v, int used) {      // used: colors 0..used-1 already appear
    if (v == N) return true;
    int limit = min(M, used + 1);         // a brand-new color is as good as any other unused one
    for (int c = 0; c < limit; c++) {
        bool ok = true;
        for (int u : nb[v])
            if (u < v && color[u] == c) { ok = false; break; }
        if (!ok) continue;
        color[v] = c;
        if (place(v + 1, max(used, c + 1))) return true;
    }
    return false;
}

bool solve(int n, vector<vector<int>>& edges, int m) {
    N = n; M = m;
    for (int i = 0; i < n; i++) nb[i].clear();
    for (auto& e : edges) { nb[e[0]].push_back(e[1]); nb[e[1]].push_back(e[0]); }
    return place(0, 0);
}
