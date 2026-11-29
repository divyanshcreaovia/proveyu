vector<int> solve(vector<int>& nums) {
    vector<int> res(nums.size());
    size_t p = 0, q = 1;
    for (int x : nums) {
        if (x > 0) { res[p] = x; p += 2; }
        else { res[q] = x; q += 2; }
    }
    return res;
}
