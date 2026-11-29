int solve(vector<string>& grid) {
    // for every land cell, explore its whole island and count it only if the cell is the island's first cell: O(cells^2)
    int rows = grid.size(), cols = grid[0].size(), count = 0;
    for (int s = 0; s < rows * cols; s++) {
        if (grid[s / cols][s % cols] != '1') continue;
        vector<char> seen(rows * cols, 0);
        vector<int> q{s};
        seen[s] = 1;
        bool first = true;
        for (size_t h = 0; h < q.size(); h++) {
            int r = q[h] / cols, c = q[h] % cols;
            if (q[h] < s) first = false;
            int dr[4] = {1, -1, 0, 0}, dc[4] = {0, 0, 1, -1};
            for (int d = 0; d < 4; d++) {
                int nr = r + dr[d], nc = c + dc[d];
                if (nr < 0 || nc < 0 || nr >= rows || nc >= cols || grid[nr][nc] != '1' || seen[nr * cols + nc]) continue;
                seen[nr * cols + nc] = 1;
                q.push_back(nr * cols + nc);
            }
        }
        if (first) count++;
    }
    return count;
}
