int solve(TreeNode* root) {
    if (!root) return 0;
    if (!root->left) return 1 + solve(root->right);
    if (!root->right) return 1 + solve(root->left);
    return 1 + min(solve(root->left), solve(root->right));
}
