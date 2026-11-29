int solve(vector<int>& nums) {
    int n = nums.size(), best = 0;
    for (int i = 0; i < n; i++)
        for (int j = i; j < n; j++) best = max(best, nums[i] ^ nums[j]);
    return best;
}
