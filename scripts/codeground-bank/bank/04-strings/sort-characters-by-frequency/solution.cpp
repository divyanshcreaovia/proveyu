string solve(string s) {
    int cnt[128] = {0};
    for (unsigned char c : s) cnt[c]++;
    vector<int> chars;
    for (int c = 0; c < 128; c++) if (cnt[c]) chars.push_back(c);
    stable_sort(chars.begin(), chars.end(), [&](int a, int b) { return cnt[a] > cnt[b]; });
    string out;
    out.reserve(s.size());
    for (int c : chars) out.append(cnt[c], (char)c);
    return out;
}
