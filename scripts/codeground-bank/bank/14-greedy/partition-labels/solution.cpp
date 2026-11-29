vector<int> solve(string s) {
    int n = s.size();
    vector<int> first(26, -1), lastIdx(26, -1);
    for (int i = 0; i < n; i++) {
        int c = s[i] - 'a';
        if (first[c] < 0) first[c] = i;
        lastIdx[c] = i;
    }
    // diff[i] > 0 while some letter's range [first, last] still spans the cut after i
    vector<int> diff(n + 1, 0);
    for (int c = 0; c < 26; c++)
        if (first[c] >= 0) { diff[first[c]]++; diff[lastIdx[c]]--; }
    vector<int> out;
    int open = 0, start = 0;
    for (int i = 0; i < n; i++) {
        open += diff[i];
        if (open == 0) { out.push_back(i - start + 1); start = i + 1; }
    }
    return out;
}
