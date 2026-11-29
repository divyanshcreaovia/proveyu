vector<int> solve(string text, string pattern) {
    int n = text.size(), m = pattern.size();
    vector<int> out;
    for (int i = 0; i + m <= n; i++) {
        int j = 0;
        while (j < m && text[i + j] == pattern[j]) j++;
        if (j == m) out.push_back(i);
    }
    if (out.empty()) out.push_back(-1);
    return out;
}
