void go(vector<int>& nums, int i, int sum, vector<int>& out) {
    if (i == (int)nums.size()) {
        out.push_back(sum);
        return;
    }
    go(nums, i + 1, sum, out);
    go(nums, i + 1, sum + nums[i], out);
}

vector<int> solve(vector<int>& nums) {
    vector<int> out;
    go(nums, 0, 0, out);
    sort(out.begin(), out.end());
    return out;
}
