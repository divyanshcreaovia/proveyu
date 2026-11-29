int solve(vector<int>& nums) {
    unsigned ans = 0;
    for (int b = 0; b < 32; b++) {
        int cnt = 0;
        for (int x : nums) cnt += ((unsigned) x >> b) & 1;
        if (cnt % 3) ans |= 1u << b;
    }
    return (int) ans;
}
