bool go(vector<int>& a, int i, int left) {
    if (i == (int)a.size()) return left == 0;
    return go(a, i + 1, left - a[i]) || go(a, i + 1, left);
}
bool solve(vector<int>& nums, int target) {
    return go(nums, 0, target);
}
