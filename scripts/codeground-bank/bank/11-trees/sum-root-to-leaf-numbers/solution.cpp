long long dfs(TreeNode* node, long long cur) {
    if (!node) return 0;
    cur = cur * 10 + node->val;
    if (!node->left && !node->right) return cur;
    return dfs(node->left, cur) + dfs(node->right, cur);
}

int solve(TreeNode* root) {
    return (int) dfs(root, 0);
}
