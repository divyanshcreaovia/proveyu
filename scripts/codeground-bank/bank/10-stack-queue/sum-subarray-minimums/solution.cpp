int solve(vector<int>& arr) {
    const long long MOD = 1000000007;
    int n = arr.size();
    // dp[i]: sum of the minimums of the subarrays that end at i
    vector<long long> dp(n);
    vector<int> st;
    long long total = 0;
    for (int i = 0; i < n; i++) {
        while (!st.empty() && arr[st.back()] >= arr[i]) st.pop_back();
        int p = st.empty() ? -1 : st.back();  // previous strictly smaller value
        dp[i] = ((p >= 0 ? dp[p] : 0) + (long long)arr[i] * (i - p)) % MOD;
        st.push_back(i);
        total = (total + dp[i]) % MOD;
    }
    return (int)total;
}
