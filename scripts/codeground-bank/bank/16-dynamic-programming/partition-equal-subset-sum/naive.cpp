bool go(vector<int>& a, int i, int diff) {
    if (i == (int)a.size()) return diff == 0;
    return go(a, i + 1, diff + a[i]) || go(a, i + 1, diff - a[i]);
}
bool solve(vector<int>& nums) {
    return go(nums, 0, 0);
}
