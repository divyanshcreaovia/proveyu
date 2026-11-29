vector<string> solve(vector<string>& board) {
    // for every O, run a BFS to see whether it reaches the border: O(cells^2)
    int rows = board.size(), cols = board[0].size();
    vector<string> out = board;
    for (int s = 0; s < rows * cols; s++) {
        if (board[s / cols][s % cols] != 'O') continue;
        vector<char> seen(rows * cols, 0);
        vector<int> q{s};
        seen[s] = 1;
        bool escapes = false;
        for (size_t h = 0; h < q.size() && !escapes; h++) {
            int r = q[h] / cols, c = q[h] % cols;
            if (r == 0 || c == 0 || r == rows - 1 || c == cols - 1) { escapes = true; break; }
            int nb[4] = {q[h] + cols, q[h] - cols, q[h] + 1, q[h] - 1};
            for (int k = 0; k < 4; k++)
                if (board[nb[k] / cols][nb[k] % cols] == 'O' && !seen[nb[k]]) { seen[nb[k]] = 1; q.push_back(nb[k]); }
        }
        if (!escapes) out[s / cols][s % cols] = 'X';
    }
    return out;
}
