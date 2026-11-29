bool solve(vector<int>& hand, int groupSize) {
    if (hand.size() % groupSize) return false;
    map<int, int> cnt;
    for (int x : hand) cnt[x]++;
    while (!cnt.empty()) {
        int start = cnt.begin()->first;
        for (int w = start; w < start + groupSize; w++) {
            auto it = cnt.find(w);
            if (it == cnt.end()) return false;
            if (--it->second == 0) cnt.erase(it);
        }
    }
    return true;
}
