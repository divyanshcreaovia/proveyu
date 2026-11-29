int solve(vector<int>& nums, int threshold) {
    int lo = 0, hi = *max_element(nums.begin(), nums.end());  // lo fails (or is 0), hi works
    while (hi - lo > 1) {
        int d = lo + (hi - lo) / 2;
        long long s = 0;
        for (int x : nums) {
            s += x / d + (x % d != 0);
            if (s > threshold) break;
        }
        if (s <= threshold) hi = d; else lo = d;
    }
    return hi;
}
