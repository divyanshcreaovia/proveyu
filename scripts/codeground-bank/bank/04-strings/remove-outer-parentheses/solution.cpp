string solve(string s) {
    string out;
    int start = 0, depth = 0;
    for (int i = 0; i < (int) s.size(); i++) {
        depth += s[i] == '(' ? 1 : -1;
        if (depth == 0) {
            out.append(s, start + 1, i - start - 1);
            start = i + 1;
        }
    }
    return out;
}
