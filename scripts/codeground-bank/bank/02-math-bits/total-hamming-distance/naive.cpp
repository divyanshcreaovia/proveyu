long long solve(vector<int>& nums) {
    int n = nums.size();
    long long total = 0;
    for (int i = 0; i < n; i++)
        for (int j = i + 1; j < n; j++) total += __builtin_popcount(nums[i] ^ nums[j]);
    return total;
}
