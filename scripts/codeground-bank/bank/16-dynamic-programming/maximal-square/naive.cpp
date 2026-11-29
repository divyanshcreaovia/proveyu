// every top-left corner and every size, checking the whole square each time
int solve(vector<vector<int>>& matrix) {
    int r = matrix.size(), c = matrix[0].size(), best = 0;
    for (int i = 0; i < r; i++)
        for (int j = 0; j < c; j++)
            for (int k = 1; i + k <= r && j + k <= c; k++) {
                bool ok = true;
                for (int a = i; a < i + k && ok; a++)
                    for (int b = j; b < j + k; b++)
                        if (matrix[a][b] != 1) { ok = false; break; }
                if (!ok) break;
                best = max(best, k);
            }
    return best * best;
}
