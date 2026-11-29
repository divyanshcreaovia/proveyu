bool solve(int n, vector<vector<int>>& prerequisites) {
    // rounds: recompute the in-degrees from scratch, then take every course with none left; O(rounds * (n + rows))
    vector<char> taken(n, 0);
    int left = n;
    while (left > 0) {
        vector<int> indeg(n, 0);
        for (auto& r : prerequisites) if (!taken[r[1]]) indeg[r[0]]++;
        int took = 0;
        for (int i = 0; i < n; i++) if (!taken[i] && indeg[i] == 0) { taken[i] = 1; took++; }
        if (!took) return false;
        left -= took;
    }
    return true;
}
