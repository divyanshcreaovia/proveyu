int solve(vector<int>& nums) {
    int n = nums.size();
    vector<int> first(2 * n + 1, -2);      // running sum s is stored at index s + n
    first[n] = -1;
    int s = 0, best = 0;
    for (int i = 0; i < n; i++) {
        s += nums[i] ? 1 : -1;
        if (first[s + n] == -2) first[s + n] = i;
        else best = max(best, i - first[s + n]);
    }
    return best;
}
