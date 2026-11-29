int solve(vector<int>& nums, int k) {
    int n = nums.size();
    vector<long long> pre(n + 1, 0);
    for (int i = 0; i < n; i++) pre[i + 1] = pre[i] + nums[i];
    const long long INF = LLONG_MAX / 4;
    vector<long long> prev(n + 1, INF), cur(n + 1);
    prev[0] = 0;
    for (int j = 1; j <= k; j++) {
        fill(cur.begin(), cur.end(), INF);
        for (int i = 1; i <= n; i++)
            for (int p = j - 1; p < i; p++)
                cur[i] = min(cur[i], max(prev[p], pre[i] - pre[p]));
        swap(prev, cur);
    }
    return (int)prev[n];
}
