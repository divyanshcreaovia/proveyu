static vector<vector<int>> B;

static bool ok(int r, int c, int d) {
    for (int i = 0; i < 9; i++)
        if (B[r][i] == d || B[i][c] == d) return false;
    for (int i = r / 3 * 3; i < r / 3 * 3 + 3; i++)
        for (int j = c / 3 * 3; j < c / 3 * 3 + 3; j++)
            if (B[i][j] == d) return false;
    return true;
}

static bool fill(int k) {  // cells in reading order, digits 1..9
    while (k < 81 && B[k / 9][k % 9]) k++;
    if (k == 81) return true;
    int r = k / 9, c = k % 9;
    for (int d = 1; d <= 9; d++)
        if (ok(r, c, d)) {
            B[r][c] = d;
            if (fill(k + 1)) return true;
            B[r][c] = 0;
        }
    return false;
}

vector<vector<int>> solve(vector<vector<int>>& board) {
    B = board;
    fill(0);
    return B;
}
