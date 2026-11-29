vector<int> solve(vector<int>& nums) {
    unsigned d = 0;
    for (int v : nums) d ^= (unsigned) v;
    unsigned low = d & (~d + 1);
    unsigned x = 0;
    for (int v : nums) if ((unsigned) v & low) x ^= (unsigned) v;
    int a = (int) x, b = (int) (d ^ x);
    return {min(a, b), max(a, b)};
}
