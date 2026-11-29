long long solve(vector<int>& nums) {
    // Fenwick tree over the ranks of the values: for each element, count the earlier ones that are larger
    int n = nums.size();
    vector<int> s = nums;
    sort(s.begin(), s.end());
    s.erase(unique(s.begin(), s.end()), s.end());
    int m = s.size();
    vector<int> bit(m + 1, 0);
    long long inv = 0;
    for (int i = 0; i < n; i++) {
        int r = lower_bound(s.begin(), s.end(), nums[i]) - s.begin() + 1;
        int le = 0;
        for (int k = r; k > 0; k -= k & -k) le += bit[k];
        inv += i - le;
        for (int k = r; k <= m; k += k & -k) bit[k]++;
    }
    return inv;
}
