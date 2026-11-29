int solve(vector<int>& nums) {
    int best = 0;
    size_t i = 0, n = nums.size();
    while (i < n) {
        if (nums[i] == 0) { i++; continue; }
        size_t j = i;
        while (j < n && nums[j] == 1) j++;
        best = max(best, (int)(j - i));
        i = j;
    }
    return best;
}
