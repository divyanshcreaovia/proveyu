vector<int> solve(vector<int>& nums, int k) {
    int n = nums.size();
    k %= n;
    vector<int> b(n);
    for (int s = 0; s < k; s++) {  // rotate by one step, k % n times
        for (int i = 0; i < n; i++) b[(i + 1) % n] = nums[i];
        nums.swap(b);
    }
    return nums;
}
