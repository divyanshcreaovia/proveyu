vector<int> solve(vector<string>& ops) {
    unordered_map<string, int> exact, prefix;  // every prefix of every stored word is counted
    vector<int> out;
    for (auto& t : ops) {
        string w = t.substr(2);
        if (t[0] == 'i' || t[0] == 'd') {
            int step = t[0] == 'i' ? 1 : -1;
            exact[w] += step;
            for (size_t len = 1; len <= w.size(); len++) prefix[w.substr(0, len)] += step;
        } else {
            auto& m = t[0] == 'e' ? exact : prefix;
            auto it = m.find(w);
            out.push_back(it == m.end() ? 0 : it->second);
        }
    }
    return out;
}
