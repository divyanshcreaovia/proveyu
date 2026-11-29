vector<int> solve(vector<int>& nums) {
    int n = nums.size();
    vector<int> res(n, -1), st;  // st: indexes still waiting for a smaller value
    for (int i = 0; i < n; i++) {
        while (!st.empty() && nums[st.back()] > nums[i]) {
            res[st.back()] = nums[i];
            st.pop_back();
        }
        st.push_back(i);
    }
    return res;
}
