int solve(TreeNode* root) {
    // iterative postorder: gain[node] = the best downward path from node
    vector<TreeNode*> order, st{root};
    while (!st.empty()) {
        TreeNode* x = st.back(); st.pop_back();
        order.push_back(x);
        if (x->left) st.push_back(x->left);
        if (x->right) st.push_back(x->right);
    }
    unordered_map<TreeNode*, int> gain;
    gain.reserve(order.size() * 2);
    int best = INT_MIN;
    for (int i = (int) order.size() - 1; i >= 0; i--) {
        TreeNode* x = order[i];
        int l = x->left ? max(gain[x->left], 0) : 0;
        int r = x->right ? max(gain[x->right], 0) : 0;
        best = max(best, x->val + l + r);
        gain[x] = x->val + max(l, r);
    }
    return best;
}
