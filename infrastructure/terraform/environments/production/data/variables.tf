variable "project" {
  description = "Project name"
  type        = string
  default     = "VProfile"

  validation {
    condition     = var.project == "VProfile"
    error_message = "Only the VProfile project is permitted."
  }
}

variable "owner" {
  description = "Project owner tag"
  type        = string
  default     = "vprofile"
}
