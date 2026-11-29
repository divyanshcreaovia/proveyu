int solve(string beginWord, string endWord, vector<string>& wordList) {
    unordered_map<string, int> id;
    id.reserve(wordList.size() * 2 + 2);
    for (size_t i = 0; i < wordList.size(); i++) id[wordList[i]] = i;
    if (!id.count(endWord)) return 0;
    vector<int> dist(wordList.size(), 0);
    queue<pair<string, int>> q;
    q.push({beginWord, 1});
    if (id.count(beginWord)) dist[id[beginWord]] = 1;
    while (!q.empty()) {
        string w = q.front().first;
        int d = q.front().second;
        q.pop();
        for (size_t i = 0; i < w.size(); i++) {
            char orig = w[i];
            for (char ch = 'a'; ch <= 'z'; ch++) {
                if (ch == orig) continue;
                w[i] = ch;
                auto it = id.find(w);
                if (it != id.end() && !dist[it->second]) {
                    if (w == endWord) return d + 1;
                    dist[it->second] = d + 1;
                    q.push({w, d + 1});
                }
            }
            w[i] = orig;
        }
    }
    return 0;
}
