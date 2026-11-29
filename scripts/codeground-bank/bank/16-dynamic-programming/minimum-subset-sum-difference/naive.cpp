int go(vector<int>& a, int i, int diff) {
    if (i == (int)a.size()) return abs(diff);
    return min(go(a, i + 1, diff + a[i]), go(a, i + 1, diff - a[i]));
}
int solve(vector<int>& nums) {
    return go(nums, 0, 0);
}
