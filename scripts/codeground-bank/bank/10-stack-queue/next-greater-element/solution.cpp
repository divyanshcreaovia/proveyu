vector<int> solve(vector<int>& nums) {
    int n = nums.size();
    vector<int> res(n, -1), st;
    for (int i = n - 1; i >= 0; i--) {
        while (!st.empty() && st.back() <= nums[i]) st.pop_back();
        if (!st.empty()) res[i] = st.back();
        st.push_back(nums[i]);
    }
    return res;
}
