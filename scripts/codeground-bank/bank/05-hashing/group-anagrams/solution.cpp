vector<vector<string>> solve(vector<string>& words) {
    unordered_map<string, int> id;
    vector<vector<string>> out;
    for (const string& w : words) {
        string cnt(26, 'a');                 // letter counts as the key
        for (char c : w) cnt[c - 'a']++;
        auto it = id.find(cnt);
        if (it == id.end()) {
            id[cnt] = out.size();
            out.push_back({w});
        } else {
            out[it->second].push_back(w);
        }
    }
    for (auto& g : out) sort(g.begin(), g.end());
    sort(out.begin(), out.end(), [](const vector<string>& a, const vector<string>& b) { return a[0] < b[0]; });
    return out;
}
