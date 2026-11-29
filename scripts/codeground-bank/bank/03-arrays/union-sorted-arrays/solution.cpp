vector<int> solve(vector<int>& a, vector<int>& b) {
    vector<int> all(a);
    all.insert(all.end(), b.begin(), b.end());
    sort(all.begin(), all.end());
    all.erase(unique(all.begin(), all.end()), all.end());
    return all;
}
