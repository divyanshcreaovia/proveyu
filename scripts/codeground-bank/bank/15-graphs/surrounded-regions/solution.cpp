vector<string> solve(vector<string>& board) {
    int rows = board.size(), cols = board[0].size();
    vector<int> q;
    auto mark = [&](int r, int c) {
        if (r >= 0 && c >= 0 && r < rows && c < cols && board[r][c] == 'O') { board[r][c] = 'S'; q.push_back(r * cols + c); }
    };
    for (int i = 0; i < rows; i++) { mark(i, 0); mark(i, cols - 1); }
    for (int j = 0; j < cols; j++) { mark(0, j); mark(rows - 1, j); }
    for (size_t h = 0; h < q.size(); h++) {
        int r = q[h] / cols, c = q[h] % cols;
        mark(r + 1, c); mark(r - 1, c); mark(r, c + 1); mark(r, c - 1);
    }
    for (auto& row : board)
        for (char& ch : row) ch = ch == 'S' ? 'O' : 'X';
    return board;
}
