int solve(vector<int>& nums, int k) {
    // two left pointers: l1 = first start with at most k distinct, l2 = first start with at most k - 1 distinct;
    // every start in [l1, l2) gives exactly k
    int n = nums.size();
    vector<int> c1(n + 1, 0), c2(n + 1, 0);
    int d1 = 0, d2 = 0, l1 = 0, l2 = 0;
    long long total = 0;
    for (int r = 0; r < n; r++) {
        int x = nums[r];
        if (c1[x]++ == 0) d1++;
        if (c2[x]++ == 0) d2++;
        while (d1 > k) { if (--c1[nums[l1++]] == 0) d1--; }
        while (d2 > k - 1) { if (--c2[nums[l2++]] == 0) d2--; }
        total += l2 - l1;
    }
    return (int)total;
}
