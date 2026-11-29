long long solve(vector<int>& nums, int target) {
    int n = nums.size();
    long long total = 0;
    for (int i = 0; i < n; i++)
        for (int j = i + 1; j < n; j++)
            if ((long long) nums[i] + nums[j] == target) total++;
    return total;
}
