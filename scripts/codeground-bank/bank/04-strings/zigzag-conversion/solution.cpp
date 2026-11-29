string solve(string s, int numRows) {
    if (numRows == 1) return s;
    vector<string> rows(min(numRows, (int)s.size()));
    int r = 0, step = 1;
    for (char c : s) {
        rows[r] += c;
        if (r == 0) step = 1;
        else if (r == numRows - 1) step = -1;
        r += step;
    }
    string out;
    for (auto& row : rows) out += row;
    return out;
}
