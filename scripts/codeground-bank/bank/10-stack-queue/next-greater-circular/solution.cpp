vector<int> solve(vector<int>& nums) {
    int n = nums.size();
    vector<int> res(n, -1), st;  // values, decreasing from bottom to top, of the elements to the right
    for (int k = 2 * n - 1; k >= 0; k--) {
        int x = nums[k % n];
        while (!st.empty() && st.back() <= x) st.pop_back();
        if (k < n && !st.empty()) res[k] = st.back();
        st.push_back(x);
    }
    return res;
}
