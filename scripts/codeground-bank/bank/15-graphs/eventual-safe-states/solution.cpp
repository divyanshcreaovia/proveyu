// colouring DFS, iterative: 0 = new, 1 = on the stack / unsafe, 2 = safe
vector<int> solve(int n, vector<vector<int>>& edges) {
    vector<vector<int>> g(n);
    for (auto& e : edges) g[e[0]].push_back(e[1]);
    vector<int> color(n, 0), it(n, 0);
    for (int s = 0; s < n; s++) {
        if (color[s]) continue;
        vector<int> st{s};
        color[s] = 1;
        while (!st.empty()) {
            int u = st.back();
            if (it[u] < (int)g[u].size()) {
                int v = g[u][it[u]];
                if (color[v] == 0) { color[v] = 1; st.push_back(v); }
                else if (color[v] == 1) {  // a cycle (or a node known to be unsafe): everything on the stack is unsafe
                    for (int x : st) it[x] = INT_MAX / 2;
                    st.clear();
                    continue;
                } else it[u]++;
            } else {
                color[u] = 2;
                st.pop_back();
                if (!st.empty()) it[st.back()]++;
            }
        }
    }
    vector<int> out;
    for (int i = 0; i < n; i++) if (color[i] == 2) out.push_back(i);
    return out;
}
