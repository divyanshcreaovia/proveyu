int pre_i;
unordered_map<int, int> where;

TreeNode* build(vector<int>& pre, int lo, int hi) {
    if (lo > hi) return nullptr;
    TreeNode* node = new TreeNode(pre[pre_i++]);
    int m = where[node->val];
    node->left = build(pre, lo, m - 1);
    node->right = build(pre, m + 1, hi);
    return node;
}

TreeNode* solve(vector<int>& preorder, vector<int>& inorder) {
    where.clear();
    for (int i = 0; i < (int) inorder.size(); i++) where[inorder[i]] = i;
    pre_i = 0;
    return build(preorder, 0, (int) inorder.size() - 1);
}
