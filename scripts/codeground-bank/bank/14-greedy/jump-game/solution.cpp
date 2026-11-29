bool solve(vector<int>& nums) {
    long long far = 0;
    for (int i = 0; i < (int)nums.size(); i++) {
        if (i > far) return false;
        far = max(far, (long long)i + nums[i]);
    }
    return true;
}
