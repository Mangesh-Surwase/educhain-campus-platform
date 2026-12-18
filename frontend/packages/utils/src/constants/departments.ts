export interface DepartmentOption {
  id: number;
  name: string;
  code: string;
}

export const DEFAULT_DEPARTMENTS: DepartmentOption[] = [
  { id: 1, name: 'Computer Engineering', code: 'COMP' },
  { id: 2, name: 'Information Technology', code: 'IT' },
  { id: 3, name: 'Electronics & Telecommunication', code: 'ENTC' },
  { id: 4, name: 'Mechanical Engineering', code: 'MECH' },
  { id: 5, name: 'Civil Engineering', code: 'CIVIL' },
  { id: 6, name: 'Electrical Engineering', code: 'ELEC' },
  { id: 7, name: 'AI & Data Science', code: 'AIDS' },
  { id: 8, name: 'MBA', code: 'MBA' },
  { id: 9, name: 'MCA', code: 'MCA' },
];
