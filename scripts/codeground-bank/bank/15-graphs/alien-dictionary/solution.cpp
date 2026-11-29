string solve(vector<string>& words) {
    bool present[26] = {}, edge[26][26] = {};
    int indeg[26] = {};
    for (auto& w : words) for (char c : w) present[c - 'a'] = true;
    for (size_t i = 0; i + 1 < words.size(); i++) {
        const string &a = words[i], &b = words[i + 1];
        size_t k = 0;
        while (k < a.size() && k < b.size() && a[k] == b[k]) k++;
        if (k < a.size() && k < b.size()) {
            int x = a[k] - 'a', y = b[k] - 'a';
            if (!edge[x][y]) { edge[x][y] = true; indeg[y]++; }
        } else if (a.size() > b.size()) return "";
    }
    string res;
    int total = 0;
    for (int c = 0; c < 26; c++) total += present[c];
    bool used[26] = {};
    while (true) {
        int pick = -1;
        for (int c = 0; c < 26 && pick < 0; c++) if (present[c] && !used[c] && indeg[c] == 0) pick = c;
        if (pick < 0) break;
        used[pick] = true;
        res += char('a' + pick);
        for (int d = 0; d < 26; d++) if (edge[pick][d]) indeg[d]--;
    }
    return (int)res.size() == total ? res : "";
}
