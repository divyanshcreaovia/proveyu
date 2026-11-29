int solve(int target, vector<int>& position, vector<int>& speed) {
    int n = position.size();
    vector<int> idx(n);
    for (int i = 0; i < n; i++) idx[i] = i;
    sort(idx.begin(), idx.end(), [&](int a, int b) { return position[a] > position[b]; });
    vector<pair<long long, long long>> st;  // arrival times (distance, speed) of the fleets, from the front
    for (int i : idx) {
        long long d = target - position[i], s = speed[i];
        if (st.empty() || d * st.back().second > st.back().first * s) st.push_back({d, s});
    }
    return st.size();
}
