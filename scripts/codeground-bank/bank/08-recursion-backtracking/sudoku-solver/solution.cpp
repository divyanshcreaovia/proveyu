static int G[9][9];
static bool inRow[9][10], inCol[9][10], inBox[9][10];

static bool search() {
    // the empty cell with the fewest possible digits
    int br = -1, bc = -1, best = 10;
    for (int r = 0; r < 9; r++)
        for (int c = 0; c < 9; c++) {
            if (G[r][c]) continue;
            int b = r / 3 * 3 + c / 3, cnt = 0;
            for (int d = 1; d <= 9; d++) cnt += !inRow[r][d] && !inCol[c][d] && !inBox[b][d];
            if (cnt < best) { best = cnt; br = r; bc = c; }
        }
    if (br < 0) return true;
    if (best == 0) return false;
    int b = br / 3 * 3 + bc / 3;
    for (int d = 1; d <= 9; d++) {
        if (inRow[br][d] || inCol[bc][d] || inBox[b][d]) continue;
        G[br][bc] = d;
        inRow[br][d] = inCol[bc][d] = inBox[b][d] = true;
        if (search()) return true;
        inRow[br][d] = inCol[bc][d] = inBox[b][d] = false;
        G[br][bc] = 0;
    }
    return false;
}

vector<vector<int>> solve(vector<vector<int>>& board) {
    memset(inRow, 0, sizeof inRow); memset(inCol, 0, sizeof inCol); memset(inBox, 0, sizeof inBox);
    for (int r = 0; r < 9; r++)
        for (int c = 0; c < 9; c++) {
            int d = G[r][c] = board[r][c];
            if (d) inRow[r][d] = inCol[c][d] = inBox[r / 3 * 3 + c / 3][d] = true;
        }
    search();
    vector<vector<int>> out(9, vector<int>(9));
    for (int r = 0; r < 9; r++)
        for (int c = 0; c < 9; c++) out[r][c] = G[r][c];
    return out;
}
