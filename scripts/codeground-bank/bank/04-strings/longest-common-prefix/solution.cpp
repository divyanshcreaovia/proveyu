string solve(vector<string>& words) {
    size_t len = words[0].size();
    for (const string& w : words) {
        size_t k = 0;
        while (k < len && k < w.size() && w[k] == words[0][k]) k++;
        len = k;
    }
    return words[0].substr(0, len);
}
