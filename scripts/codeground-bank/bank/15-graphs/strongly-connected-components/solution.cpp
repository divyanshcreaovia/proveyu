// Tarjan, recursive
vector<vector<int>> g;
vector<int> tin, low, stk;
vector<char> onStack;
int timer, comps;
void dfs(int u) {
    tin[u] = low[u] = ++timer;
    stk.push_back(u);
    onStack[u] = 1;
    for (int v : g[u]) {
        if (!tin[v]) { dfs(v); low[u] = min(low[u], low[v]); }
        else if (onStack[v]) low[u] = min(low[u], tin[v]);
    }
    if (low[u] == tin[u]) {
        comps++;
        while (true) {
            int x = stk.back();
            stk.pop_back();
            onStack[x] = 0;
            if (x == u) break;
        }
    }
}
int solve(int n, vector<vector<int>>& edges) {
    g.assign(n, {});
    for (auto& e : edges) g[e[0]].push_back(e[1]);
    tin.assign(n, 0); low.assign(n, 0); onStack.assign(n, 0); stk.clear();
    timer = comps = 0;
    for (int i = 0; i < n; i++) if (!tin[i]) dfs(i);
    return comps;
}
