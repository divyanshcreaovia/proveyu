string solve(string s) {
    string out;
    out.reserve(s.size());
    int end = (int) s.size();
    for (int i = (int) s.size() - 1; i >= -1; i--) {
        if (i == -1 || s[i] == ' ') {
            if (!out.empty()) out += ' ';
            out.append(s, i + 1, end - i - 1);
            end = i;
        }
    }
    return out;
}
