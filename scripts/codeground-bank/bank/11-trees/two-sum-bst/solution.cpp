bool solve(TreeNode* root, int k) {
    unordered_set<int> seen;
    vector<TreeNode*> st;
    if (root) st.push_back(root);
    while (!st.empty()) {
        TreeNode* n = st.back(); st.pop_back();
        if (seen.count(k - n->val)) return true;
        seen.insert(n->val);
        if (n->left) st.push_back(n->left);
        if (n->right) st.push_back(n->right);
    }
    return false;
}
