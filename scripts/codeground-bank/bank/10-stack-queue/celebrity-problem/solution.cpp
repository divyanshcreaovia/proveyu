int solve(vector<vector<int>>& mat) {
    int n = mat.size();
    vector<int> st;
    for (int i = 0; i < n; i++) st.push_back(i);
    while (st.size() > 1) {
        int a = st.back(); st.pop_back();
        int b = st.back(); st.pop_back();
        st.push_back(mat[a][b] ? b : a);  // whoever knows the other one is not the celebrity
    }
    int c = st[0];
    for (int i = 0; i < n; i++)
        if (i != c && (mat[c][i] || !mat[i][c])) return -1;
    return c;
}
