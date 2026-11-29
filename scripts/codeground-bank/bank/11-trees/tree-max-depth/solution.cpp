int solve(TreeNode* root) {
    if (!root) return 0;
    return 1 + max(solve(root->left), solve(root->right));
}
