vector<int> par;
int findRoot(int x) { return par[x] == x ? x : par[x] = findRoot(par[x]); }
vector<int> solve(vector<vector<int>>& edges) {
    par.assign(edges.size() + 1, 0);
    for (size_t i = 0; i < par.size(); i++) par[i] = i;
    for (auto& e : edges) {
        int a = findRoot(e[0]), b = findRoot(e[1]);
        if (a == b) return e;
        par[a] = b;
    }
    return {};
}
